package com.microgames.fallenempire.battle.maneuvers;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.entities.BattleActiveModifier;
import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleCooldown;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.BattleContact;
import com.microgames.fallenempire.battle.combat.ContactMemory;
import com.microgames.fallenempire.battle.repository.BattleContactRepository;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.ModifierSource;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.OrderTypeModifier;
import com.microgames.fallenempire.battle.orders.ResolvedOrder;
import com.microgames.fallenempire.battle.repository.BattleActiveModifierRepository;
import com.microgames.fallenempire.battle.repository.BattleAcquisitionRepository;
import com.microgames.fallenempire.battle.repository.BattleCooldownRepository;
import com.microgames.fallenempire.battle.repository.BattleStackRepository;
import com.microgames.fallenempire.battle.repository.BattleVisibilityRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeModifierRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeRepository;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Ejecuta las órdenes ya resueltas (OrderResolver) y hace avanzar las misiones.
 * Lo llamará el resolvedor de turnos, dentro de su transacción, en este orden:
 *   1. applyReinforcements   2. applyOrders   ...disparos...   N. advanceMissions
 * La lógica sobre los grupos está en StackManeuvers; aquí solo hay persistencia.
 */
@Service
public class OrderExecutionService {

    /** Grupo y orden efectiva que le toca este turno. */
    public record Assignment(BattleStack stack, ResolvedOrder order) {
    }

    private final BattleStackRepository stacks;
    private final BattleCooldownRepository cooldowns;
    private final BattleVisibilityRepository visibilities;
    private final BattleContactRepository contacts;
    private final OrderTypeModifierRepository orderModifiers;
    private final BattleActiveModifierRepository activeModifiers;
    private final BattleAcquisitionRepository acquisitions;
    private final OrderTypeRepository orderTypes;

    public OrderExecutionService(BattleStackRepository stacks,
                                 BattleCooldownRepository cooldowns,
                                 BattleVisibilityRepository visibilities,
                                 OrderTypeModifierRepository orderModifiers,
                                 BattleActiveModifierRepository activeModifiers,
                                 BattleAcquisitionRepository acquisitions,
                                 OrderTypeRepository orderTypes,
                                 BattleContactRepository contacts) {
        this.contacts = contacts;
        this.acquisitions = acquisitions;
        this.orderTypes = orderTypes;
        this.stacks = stacks;
        this.cooldowns = cooldowns;
        this.visibilities = visibilities;
        this.orderModifiers = orderModifiers;
        this.activeModifiers = activeModifiers;
    }

    // ---------- 1. Refuerzos ----------

    @Transactional
    public List<ManeuverEvent> applyReinforcements(List<Assignment> assignments) {
        List<ManeuverEvent> events = new ArrayList<>();
        for (Assignment a : assignments) {
            OrderType type = a.order().orderType();
            if (type == null || type.getBehavior() != OrderBehavior.REINFORCE) {
                continue;
            }
            BattleStack contributor = a.stack();
            BattleStack receptor = a.order().targetStack();
            Long contributorId = contributor.getId();

            mergeCooldowns(contributor, receptor);
            mergeVisibility(contributor, receptor);
            mergeAcquisitions(contributor, receptor);
            StackManeuvers.merge(receptor, contributor);
            stacks.delete(contributor);   // sus órdenes, adquisiciones y visibilidades caen por ON DELETE CASCADE

            events.add(new ManeuverEvent(ManeuverEvent.Type.REINFORCED, contributorId, receptor.getId()));
        }
        return events;
    }

    // ---------- 2. Órdenes: dividir, cancelar, iniciar misiones ----------

    @Transactional
    public List<ManeuverEvent> applyOrders(List<Assignment> assignments, int currentTurn, ZoneGeometry geometry) {
        List<ManeuverEvent> events = new ArrayList<>();
        for (Assignment a : assignments) {
            ResolvedOrder resolved = a.order();
            if (resolved.continuesMission()) {
                continue;
            }
            OrderType type = resolved.orderType();
            BattleStack stack = a.stack();

            if (type.getBehavior() == OrderBehavior.HOLD || type.getBehavior() == OrderBehavior.REINFORCE) {
                continue;   // HOLD no hace nada (también el grupo que se queda al dividir); REINFORCE ya se aplicó
            }
            if (type.getBehavior() == OrderBehavior.WITHDRAW) {
                // Retirada de la artillería que espera su andanada: cancela la orden y se retira en tránsito.
                if (StackManeuvers.barragePending(stack, currentTurn)) {
                    orderTypes.findAll().stream().filter(t -> t.getBehavior() == OrderBehavior.BARRAGE).findFirst()
                            .ifPresent(barrage -> cooldownWhenStopped(stack, barrage));
                    activeModifiers.deleteByStackIdAndModifierSource(stack.getId(), ModifierSource.ORDER);
                    StackManeuvers.withdrawFromPosition(stack, currentTurn, geometry);
                    withdrawPenaltyIfStopped(stack, currentTurn);
                    events.add(new ManeuverEvent(ManeuverEvent.Type.RETREAT_STARTED, stack.getId(), null));
                    continue;
                }
                // Retirada de un grupo que ejecuta una orden con efecto: la cancela (también el efecto de todo el bando,
                // si lo era) y se retira en tránsito. El enfriamiento empieza al terminar de retirarse.
                if (StackManeuvers.effectActive(stack, currentTurn)) {
                    OrderType effect = stack.getEffectOrder();
                    if (effect != null) {
                        cooldownWhenStopped(stack, effect);
                        if (effect.isSideWide()) {
                            activeModifiers.deleteBySideIdAndModifierSourceAndSourceCodeAndStackIsNull(
                                    stack.getSide().getId(), ModifierSource.ORDER, effect.getCode());
                        }
                    }
                    activeModifiers.deleteByStackIdAndModifierSource(stack.getId(), ModifierSource.ORDER);
                    stack.setEffectOrder(null);
                    stack.setEffectUntilTurn(null);
                    StackManeuvers.withdrawFromPosition(stack, currentTurn, geometry);
                    withdrawPenaltyIfStopped(stack, currentTurn);
                    events.add(new ManeuverEvent(ManeuverEvent.Type.RETREAT_STARTED, stack.getId(), null));
                    continue;
                }
                // Retirada: cancela la misión y vuelve, sin disparar, a la zona anterior a su origen.
                if (StackManeuvers.canCancelMission(stack)) {
                    forgetBoostedLocks(stack, stack.getMissionOrder());
                    cooldownWhenStopped(stack, stack.getMissionOrder());
                    StackManeuvers.cancelMission(stack, StackManeuvers.defaultRetreatZone(stack), currentTurn, geometry);
                    withdrawPenaltyIfStopped(stack, currentTurn);
                    activeModifiers.deleteByStackIdAndModifierSource(stack.getId(), ModifierSource.ORDER);
                    events.add(new ManeuverEvent(ManeuverEvent.Type.MISSION_CANCELLED, stack.getId(), null));
                }
                continue;
            }
            if (type.getBehavior() == OrderBehavior.FALL_BACK) {
                // Repliegue controlado desde la posición, a la zona elegida.
                int zone = resolved.targetZone() != null
                        ? resolved.targetZone()
                        : StackManeuvers.defaultRetreatZone(stack);
                retreat(stack, resolved.percent(), zone, currentTurn, geometry, events);
                continue;
            }
            if (type.getBehavior() == OrderBehavior.EFFECT
                    || type.getBehavior() == OrderBehavior.BARRAGE
                    || type.getBehavior() == OrderBehavior.ENERGY_TRANSFER) {
                // Órdenes sin movimiento: el grupo sigue en posición. Los puntos de mando se vuelven a mirar aquí
                // porque dos órdenes del mismo turno pudieron validarse con los mismos puntos.
                if (!spendCommand(stack, type)) {
                    continue;
                }
                switch (type.getBehavior()) {
                    case EFFECT -> applyEffect(stack, type, currentTurn);
                    case BARRAGE -> startBarrage(stack, type, currentTurn);
                    default -> transferEnergy(stack, resolved.targetStack());
                }
                events.add(new ManeuverEvent(ManeuverEvent.Type.EFFECT_APPLIED, stack.getId(),
                        resolved.targetStack() != null ? resolved.targetStack().getId() : null));
                continue;
            }
            startMission(stack, type, resolved.percent(), resolved.targetStack(), resolved.targetZone(),
                    resolved.throttle(), currentTurn, geometry, events);
        }
        return events;
    }

    /** Descuenta los puntos de mando de la orden. false si el bando ya no tiene bastantes. */
    private static boolean spendCommand(BattleStack stack, OrderType type) {
        int cost = type.getCommandPointCost();
        if (cost <= 0) {
            return true;
        }
        if (stack.getSide().getCommandPoints() < cost) {
            return false;
        }
        stack.getSide().setCommandPoints(stack.getSide().getCommandPoints() - cost);
        return true;
    }

    /**
     * Efecto de una orden sin movimiento: sus modificadores duran durationTurns (este turno incluido), en el grupo o,
     * si la orden es sideWide, en todos los grupos del bando. El enfriamiento cuenta desde que termina el efecto.
     */
    private void applyEffect(BattleStack stack, OrderType type, int currentTurn) {
        int lastTurn = currentTurn + Math.max(1, type.getDurationTurns()) - 1;
        stack.setEffectOrder(type);   // mientras dura, el grupo solo puede mantener posición
        stack.setEffectUntilTurn(lastTurn);
        copyOrderModifiers(stack, type, lastTurn, type.isSideWide());
        applyCooldown(stack, type, lastTurn + 1);
    }

    /**
     * Artillería móvil: espera a que su arma de distancia (arma 2) esté lista y dispara con ella ese turno; el arma 1
     * no dispara mientras dure, salvo para devolver el fuego. Mientras espera va al 75 % de marcha y sus
     * modificadores (delata menos, el enemigo pierde antes la información) siguen activos. El enfriamiento empieza
     * tras la andanada.
     */
    private void startBarrage(BattleStack stack, OrderType type, int currentTurn) {
        int fireTurn = Math.max(currentTurn, stack.getSlot2ReadyAtTurn());
        stack.setBarrageTurn(fireTurn);
        copyOrderModifiers(stack, type, fireTurn);
    }

    /**
     * Transfiere escudo a un grupo propio a 1 zona o menos: hasta el 25 % del escudo máximo del grupo que la da, sin pasar
     * del escudo que le queda ni de lo que le falta al receptor (lo que no cabe se queda en el grupo que la da).
     */
    private static void transferEnergy(BattleStack giver, BattleStack target) {
        if (target == null || target.getShipCount() <= 0) {
            return;
        }
        double give = StackManeuvers.energyTransferAmount(giver, target);
        giver.setShieldPool(giver.getShieldPool() - give);
        target.setShieldPool(target.getShieldPool() + give);
    }

    /**
     * Tras el combate: las andanadas de artillería ya disparadas terminan y empieza su enfriamiento.
     * nextTurn = turno siguiente al resuelto.
     */
    @Transactional
    public void finishBarrages(Collection<BattleStack> battleStacks, int nextTurn) {
        OrderType barrage = null;
        for (BattleStack s : battleStacks) {
            if (s.getBarrageTurn() == null || s.getBarrageTurn() >= nextTurn) {
                continue;
            }
            s.setBarrageTurn(null);
            if (barrage == null) {
                barrage = orderTypes.findAll().stream()
                        .filter(t -> t.getBehavior() == OrderBehavior.BARRAGE)
                        .findFirst().orElse(null);
            }
            applyCooldown(s, barrage, nextTurn);
        }
    }

    /** Repliegue desde la posición: la parte comprometida se separa y se retira a la zona elegida. */
    private void retreat(BattleStack stack, int percent, int zone, int currentTurn, ZoneGeometry geometry,
                         List<ManeuverEvent> events) {
        BattleStack mover = splitOff(stack, percent, events);
        StackManeuvers.retreat(mover, zone, currentTurn, geometry);
        events.add(new ManeuverEvent(ManeuverEvent.Type.RETREAT_STARTED, mover.getId(), null));
    }

    /**
     * Dividir (BattleOrderService.splitGroup): separa ya 'ships' naves en un grupo nuevo, libre, en la misma zona, con
     * la táctica, la munición, el combustible, los enfriamientos y lo que el enemigo sabe del grupo. Devuelve el nuevo.
     */
    @Transactional
    public BattleStack splitShips(BattleStack stack, int ships) {
        return separate(stack, ships, new ArrayList<>());
    }

    /** Separa las naves comprometidas en un grupo nuevo (el resto se queda en HOLD). Sin división, el mismo grupo. */
    private BattleStack splitOff(BattleStack stack, int percent, List<ManeuverEvent> events) {
        int sent = BattleRules.shipsSent(stack.getShipCount(), percent);
        return sent >= stack.getShipCount() ? stack : separate(stack, sent, events);
    }

    /** Crea el grupo nuevo con 'sent' naves del grupo y le copia enfriamientos y visibilidad. */
    private BattleStack separate(BattleStack stack, int sent, List<ManeuverEvent> events) {
        BattleStack child = StackManeuvers.split(stack, sent);
        stacks.save(child);
        copyCooldowns(stack, child);
        copyVisibility(stack, child);
        events.add(new ManeuverEvent(ManeuverEvent.Type.SPLIT, stack.getId(), child.getId()));
        return child;
    }

    private void startMission(BattleStack stack, OrderType type, int percent, BattleStack target, Integer chosenZone,
                              Integer chosenThrottle, int currentTurn, ZoneGeometry geometry, List<ManeuverEvent> events) {
        BattleStack mover = splitOff(stack, percent, events);   // el padre se queda en HOLD
        if (Reconnaissance.is(type)) {
            // Controles de la misión: postquemadores y maniobras de emergencia apagados (viaja a la marcha de la orden).
            mover.setAfterburners(false);
            mover.setEmergencyManeuvers(false);
        }

        BattleStack strikeTarget = type.getBehavior() == OrderBehavior.STRIKE ? target : null;
        // Incursión: va a la zona donde está ahora su objetivo. El resto: la zona elegida o el desplazamiento de la orden.
        int destination = strikeTarget != null
                ? strikeTarget.getZoneIndex()
                : StackManeuvers.missionDestination(mover, type, chosenZone);
        int travel = destination == mover.getZoneIndex() && StackManeuvers.position(mover, geometry) == geometry.center(destination)
                ? 0
                : geometry.travelTurnsFrom(StackManeuvers.position(mover, geometry), destination,
                        StackManeuvers.missionSpeed(mover, type, chosenThrottle));

        StackManeuvers.startMission(mover, type, destination, travel, currentTurn);
        mover.setMissionThrottle(chosenThrottle);
        if (strikeTarget != null) {
            mover.setMissionTargetId(strikeTarget.getId());
        }
        // Las bonificaciones de destino (todas las del fuego de apoyo; la adquisición del bombardeo) valen desde que
        // llega hasta que emprende el regreso; las demás, toda la misión.
        int arrival = currentTurn + travel;
        int stationLast = StackManeuvers.stationLastTurn(type, travel, currentTurn);
        int missionLast = StackManeuvers.missionLastTurn(type, travel, currentTurn);
        for (OrderTypeModifier m : orderModifiers.findByOrderTypeId(type.getId())) {
            boolean onStation = type.isModifiersOnStation() || m.isOnStation();
            saveOrderModifier(mover, type, m, onStation ? arrival : 0, onStation ? stationLast : missionLast, false);
        }
        events.add(new ManeuverEvent(ManeuverEvent.Type.MISSION_STARTED, mover.getId(), null));
    }

    // ---------- Tras el combate: misiones fracasadas ----------

    /** Las misiones encubiertas detectadas se retiran como con la orden WITHDRAW (en tránsito, a la zona anterior a su origen). */
    @Transactional
    public List<ManeuverEvent> failMissions(Collection<BattleStack> failed, int currentTurn, ZoneGeometry geometry) {
        List<ManeuverEvent> events = new ArrayList<>();
        for (BattleStack s : failed) {
            // También de vuelta: un encubierto detectado al regresar se retira para escapar.
            if (s.getMissionPhase() == null || s.getMissionPhase() == MissionPhase.NONE) {
                continue;
            }
            forgetBoostedLocks(s, s.getMissionOrder());
            cooldownWhenStopped(s, s.getMissionOrder());
            StackManeuvers.cancelMission(s, currentTurn, geometry);
            withdrawPenaltyIfStopped(s, currentTurn);
            activeModifiers.deleteByStackIdAndModifierSource(s.getId(), ModifierSource.ORDER);
            events.add(new ManeuverEvent(ManeuverEvent.Type.MISSION_FAILED, s.getId(), null));
        }
        return events;
    }

    /**
     * Misiones canceladas (el reconocimiento detectado): vuelven a su origen a la marcha de la cancelación, con todo
     * bloqueado (StackManeuvers.cancelToOrigin). Conservan la orden: su enfriamiento empieza al llegar.
     */
    @Transactional
    public List<ManeuverEvent> cancelMissions(Collection<BattleStack> cancelled, int currentTurn,
                                              ZoneGeometry geometry) {
        List<ManeuverEvent> events = new ArrayList<>();
        for (BattleStack s : cancelled) {
            if (!StackManeuvers.canCancelMission(s)) {
                continue;
            }
            StackManeuvers.cancelToOrigin(s, currentTurn, geometry);
            activeModifiers.deleteByStackIdAndModifierSource(s.getId(), ModifierSource.ORDER);
            events.add(new ManeuverEvent(ManeuverEvent.Type.MISSION_ABORTED, s.getId(), null));
        }
        return events;
    }

    /**
     * Copia los modificadores de la orden al grupo que la ejecuta (así cambiar el catálogo no altera misiones en curso).
     * Caducan solos con expiresAtTurn; si la misión se cancela, se borran.
     */
    private void copyOrderModifiers(BattleStack mover, OrderType type, int lastTurn) {
        copyOrderModifiers(mover, type, 0, lastTurn, false);
    }

    private void copyOrderModifiers(BattleStack mover, OrderType type, int lastTurn, boolean sideWide) {
        copyOrderModifiers(mover, type, 0, lastTurn, sideWide);
    }

    /** sideWide: el modificador vale para todos los grupos del bando (stack = null). */
    private void copyOrderModifiers(BattleStack mover, OrderType type, int firstTurn, int lastTurn,
                                    boolean sideWide) {
        for (OrderTypeModifier m : orderModifiers.findByOrderTypeId(type.getId())) {
            saveOrderModifier(mover, type, m, firstTurn, lastTurn, sideWide);
        }
    }

    private void saveOrderModifier(BattleStack mover, OrderType type, OrderTypeModifier m, int firstTurn, int lastTurn,
                                   boolean sideWide) {
        BattleActiveModifier copy = new BattleActiveModifier();
        copy.setSide(mover.getSide());
        copy.setStack(sideWide ? null : mover);
        copy.setModifierSource(ModifierSource.ORDER);
        copy.setSourceCode(type.getCode());
        copy.setShipClass(m.getShipClass());
        copy.setStat(m.getStat());
        copy.setOperation(m.getOperation());
        copy.setAmount(m.getAmount());
        copy.setStartsAtTurn(firstTurn);
        copy.setExpiresAtTurn(lastTurn);
        activeModifiers.save(copy);
    }

    // ---------- Final del turno: avanzar misiones ----------

    @Transactional
    public List<ManeuverEvent> advanceMissions(Collection<BattleStack> battleStacks, int nextTurn) {
        return advanceMissions(battleStacks, nextTurn, null);
    }

    /** geometry: para el regreso rápido del bombardeo (null en los tests que no lo usan: vuelve al ritmo de la ida). */
    @Transactional
    public List<ManeuverEvent> advanceMissions(Collection<BattleStack> battleStacks, int nextTurn,
                                               ZoneGeometry geometry) {
        List<ManeuverEvent> events = new ArrayList<>();
        for (BattleStack s : battleStacks) {
            if (s.getMissionPhase() == MissionPhase.NONE) {
                continue;
            }
            boolean emergency = StackManeuvers.inEmergencyWithdrawal(s);
            MissionOutcome outcome = StackManeuvers.advance(s, nextTurn, geometry);
            switch (outcome.kind()) {
                case ARRIVED -> events.add(new ManeuverEvent(ManeuverEvent.Type.ARRIVED, s.getId(), null));
                case RETURN_STARTED -> events.add(new ManeuverEvent(ManeuverEvent.Type.RETURN_STARTED, s.getId(), null));
                case FINISHED -> {
                    applyCooldown(s, outcome.finishedOrder(), nextTurn);
                    // Las bonificaciones de la misión terminan con ella (el regreso rápido puede acabar antes de su caducidad).
                    activeModifiers.deleteByStackIdAndModifierSource(s.getId(), ModifierSource.ORDER);
                    forgetBoostedLocks(s, outcome.finishedOrder());
                    if (emergency) {
                        applyWithdrawPenalty(s, nextTurn);
                    }
                    events.add(new ManeuverEvent(ManeuverEvent.Type.MISSION_ENDED, s.getId(), null));
                }
                default -> { }
            }
        }
        return events;
    }

    /**
     * Las fijaciones conseguidas con una bonificación de adquisición de la orden (bombardeo) no se heredan: al terminar
     * la misión, o al cancelarse o fracasar, el grupo pierde todas sus fijaciones y las vuelve a ganar a ritmo normal.
     */
    private void forgetBoostedLocks(BattleStack stack, OrderType order) {
        if (order == null || order.getId() == null) {
            return;
        }
        boolean boosted = orderModifiers.findByOrderTypeId(order.getId()).stream()
                .anyMatch(m -> m.getStat() == ModifierStat.ACQUISITION && m.getAmount() > 1.0);
        if (!boosted) {
            return;
        }
        for (BattleAcquisition a : acquisitions.findByAttackerStackId(stack.getId())) {
            if (a.getProgress() > 0) {
                a.setProgress(0);
                acquisitions.save(a);
            }
        }
    }

    // ---------- Cooldowns y visibilidad ----------

    /** La retirada terminó en el sitio (ya estaba en la zona de retirada): la penalización cuenta desde el turno siguiente. */
    private void withdrawPenaltyIfStopped(BattleStack stack, int currentTurn) {
        if (stack.getMissionPhase() == null || stack.getMissionPhase() == MissionPhase.NONE) {
            applyWithdrawPenalty(stack, currentTurn + 1);
        }
    }

    /**
     * Retirada de emergencia terminada: todas las órdenes del grupo, salvo mantener posición y el repliegue, suman
     * WITHDRAW_ORDER_PENALTY_TURNS de enfriamiento, encima del que ya tuvieran (desde nextTurn, el primer turno libre).
     */
    private void applyWithdrawPenalty(BattleStack stack, int nextTurn) {
        Map<Long, BattleCooldown> existing = new HashMap<>();
        for (BattleCooldown c : cooldowns.findByStackId(stack.getId())) {
            // La orden cancelada empieza ahora su enfriamiento (y luego suma la penalización, como las demás).
            if (c.getAvailableFromTurn() == StackManeuvers.COOLDOWN_AFTER_MISSION) {
                c.setAvailableFromTurn(nextTurn + c.getOrderType().getCooldownTurns());
                cooldowns.save(c);
            }
            existing.put(c.getOrderType().getId(), c);
        }
        for (OrderType type : orderTypes.findAll()) {
            OrderBehavior b = type.getBehavior();
            if (b == OrderBehavior.HOLD || b == OrderBehavior.FALL_BACK || b == OrderBehavior.WITHDRAW) {
                continue;
            }
            BattleCooldown cd = existing.get(type.getId());
            if (cd == null) {
                cd = new BattleCooldown();
                cd.setStack(stack);
                cd.setOrderType(type);
                cd.setAvailableFromTurn(nextTurn);
            }
            cd.setAvailableFromTurn(Math.max(cd.getAvailableFromTurn(), nextTurn)
                    + StackManeuvers.WITHDRAW_ORDER_PENALTY_TURNS);
            cooldowns.save(cd);
        }
    }

    /**
     * Misión u orden cancelada (retirada o fracaso): su enfriamiento queda pendiente hasta que el grupo termine de
     * retirarse (applyWithdrawPenalty lo empieza entonces). Hasta ese momento la orden no se puede volver a dar.
     */
    private void cooldownWhenStopped(BattleStack stack, OrderType order) {
        if (order == null || order.getCooldownTurns() <= 0) {
            return;
        }
        BattleCooldown cd = cooldowns.findByStackId(stack.getId()).stream()
                .filter(c -> c.getOrderType().getId().equals(order.getId()))
                .findFirst()
                .orElseGet(() -> {
                    BattleCooldown created = new BattleCooldown();
                    created.setStack(stack);
                    created.setOrderType(order);
                    return created;
                });
        cd.setAvailableFromTurn(StackManeuvers.COOLDOWN_AFTER_MISSION);
        cooldowns.save(cd);
    }

    /** El cooldown empieza al terminar la misión: el grupo vuelve a poder usarla en nextTurn + cooldownTurns. */
    private void applyCooldown(BattleStack stack, OrderType order, int nextTurn) {
        if (order == null || order.getCooldownTurns() <= 0) {
            return;   // misión cancelada (order == null) o orden sin cooldown
        }
        BattleCooldown cd = cooldowns.findByStackId(stack.getId()).stream()
                .filter(c -> c.getOrderType().getId().equals(order.getId()))
                .findFirst()
                .orElseGet(() -> {
                    BattleCooldown created = new BattleCooldown();
                    created.setStack(stack);
                    created.setOrderType(order);
                    return created;
                });
        cd.setAvailableFromTurn(nextTurn + order.getCooldownTurns());
        cooldowns.save(cd);
    }

    /** El hijo hereda los cooldowns del padre: dividir no sirve para esquivarlos. */
    private void copyCooldowns(BattleStack parent, BattleStack child) {
        for (BattleCooldown c : cooldowns.findByStackId(parent.getId())) {
            BattleCooldown copy = new BattleCooldown();
            copy.setStack(child);
            copy.setOrderType(c.getOrderType());
            copy.setAvailableFromTurn(c.getAvailableFromTurn());
            cooldowns.save(copy);
        }
    }

    /** Al unir, el receptor conserva el MAYOR cooldown de cada orden. Los del aportante se eliminan. */
    private void mergeCooldowns(BattleStack contributor, BattleStack receptor) {
        List<BattleCooldown> from = cooldowns.findByStackId(contributor.getId());
        Map<Long, BattleCooldown> receptorByOrder = new HashMap<>();
        for (BattleCooldown c : cooldowns.findByStackId(receptor.getId())) {
            receptorByOrder.put(c.getOrderType().getId(), c);
        }
        for (BattleCooldown c : from) {
            BattleCooldown existing = receptorByOrder.get(c.getOrderType().getId());
            if (existing != null) {
                existing.setAvailableFromTurn(Math.max(existing.getAvailableFromTurn(), c.getAvailableFromTurn()));
                cooldowns.save(existing);
            } else {
                BattleCooldown copy = new BattleCooldown();
                copy.setStack(receptor);
                copy.setOrderType(c.getOrderType());
                copy.setAvailableFromTurn(c.getAvailableFromTurn());
                cooldowns.save(copy);
            }
        }
        cooldowns.deleteAll(from);
    }

    /** El hijo nace con la misma visibilidad que el padre; el paso de visibilidad del turno la recalcula. */
    private void copyVisibility(BattleStack parent, BattleStack child) {
        for (BattleVisibility v : visibilities.findByTargetStackId(parent.getId())) {
            BattleVisibility copy = new BattleVisibility();
            copy.setObserverSide(v.getObserverSide());
            copy.setTargetStack(child);
            copy.setIntel(v.getIntel());
            copy.setRevealedUntilTurn(v.getRevealedUntilTurn());
            visibilities.save(copy);
        }
        // y hereda lo que el enemigo recordaba del padre (herencia de información)
        for (BattleContact c : contacts.findByTargetStackId(parent.getId())) {
            BattleContact copy = new BattleContact();
            copy.setObserverSide(c.getObserverSide());
            copy.setTargetStackId(child.getId());
            ContactMemory.copy(c, copy);
            contacts.save(copy);
        }
    }

    /**
     * Al unir, el enemigo conserva lo que mejor conocía de los dos grupos: la mayor inteligencia y el revelado más
     * largo (el grupo unido es más grande, no más difícil de ver).
     */
    private void mergeVisibility(BattleStack contributor, BattleStack receptor) {
        Map<Long, BattleVisibility> receptorBySide = new HashMap<>();
        for (BattleVisibility v : visibilities.findByTargetStackId(receptor.getId())) {
            receptorBySide.put(v.getObserverSide().getId(), v);
        }
        for (BattleVisibility c : visibilities.findByTargetStackId(contributor.getId())) {
            BattleVisibility r = receptorBySide.get(c.getObserverSide().getId());
            if (r == null) {
                r = new BattleVisibility();
                r.setObserverSide(c.getObserverSide());
                r.setTargetStack(receptor);
            }
            r.setIntel(Math.max(r.getIntel(), c.getIntel()));
            r.setRevealedUntilTurn(Math.max(r.getRevealedUntilTurn(), c.getRevealedUntilTurn()));
            visibilities.save(r);
        }
    }

    /**
     * Fijaciones de blanco (por arma): el grupo unido conserva sus canales con la menor de las dos fijaciones sobre
     * cada enemigo, y cada computadora enemiga que seguía a cualquiera de los dos sigue al grupo unido con la mejor
     * (fusionar no sirve para que el enemigo pierda la fijación).
     */
    private void mergeAcquisitions(BattleStack contributor, BattleStack receptor) {
        // Fijaciones propias: el grupo unido se queda con la MENOR de las dos (si uno no tenía fijado el blanco, la
        // pierde), para no sumar fijaciones ya hechas reforzando.
        Map<String, Double> contributorByTarget = new HashMap<>();
        for (BattleAcquisition c : acquisitions.findByAttackerStackId(contributor.getId())) {
            contributorByTarget.put(c.getSlot() + ":" + c.getTargetStack().getId(), c.getProgress());
        }
        for (BattleAcquisition r : acquisitions.findByAttackerStackId(receptor.getId())) {
            double merged = mergedOwnLock(r.getProgress(),
                    contributorByTarget.get(r.getSlot() + ":" + r.getTargetStack().getId()));
            if (merged != r.getProgress()) {
                r.setProgress(merged);
                acquisitions.save(r);
            }
        }

        Map<String, BattleAcquisition> enemyByAttacker = new HashMap<>();
        for (BattleAcquisition a : acquisitions.findByTargetStackId(receptor.getId())) {
            enemyByAttacker.put(a.getAttackerStack().getId() + ":" + a.getSlot(), a);
        }
        for (BattleAcquisition c : acquisitions.findByTargetStackId(contributor.getId())) {
            BattleAcquisition r = enemyByAttacker.get(c.getAttackerStack().getId() + ":" + c.getSlot());
            if (r == null) {
                // el canal que seguía al que se une pasa a seguir al grupo unido
                r = new BattleAcquisition();
                r.setAttackerStack(c.getAttackerStack());
                r.setSlot(c.getSlot());
                r.setChannel(c.getChannel());
                r.setTargetStack(receptor);
            }
            r.setProgress(Math.max(r.getProgress(), c.getProgress()));
            acquisitions.save(r);
        }
    }

    /** Fijación propia del grupo unido: la menor de las dos; sin fijación en uno de ellos (null), ninguna. */
    static double mergedOwnLock(double receptorProgress, Double contributorProgress) {
        return contributorProgress == null ? 0 : Math.min(receptorProgress, contributorProgress);
    }
}
