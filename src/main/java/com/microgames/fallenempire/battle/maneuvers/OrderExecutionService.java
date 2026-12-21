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
import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.repository.BattleOrderRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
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
    private final BattleOrderRepository orders;
    private final ShipClassWeaponRepository loadouts;

    public OrderExecutionService(BattleStackRepository stacks,
                                 BattleCooldownRepository cooldowns,
                                 BattleVisibilityRepository visibilities,
                                 OrderTypeModifierRepository orderModifiers,
                                 BattleActiveModifierRepository activeModifiers,
                                 BattleAcquisitionRepository acquisitions,
                                 OrderTypeRepository orderTypes,
                                 BattleContactRepository contacts,
                                 BattleOrderRepository orders,
                                 ShipClassWeaponRepository loadouts) {
        this.orders = orders;
        this.loadouts = loadouts;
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
            if (type.getBehavior() == OrderBehavior.WITHDRAW && Bombing.is(stack.getMissionOrder())) {
                // El bombardeo se cancela sin castigo: vuelve a su origen, sin enfriamiento (Bombing).
                if (StackManeuvers.canCancelMission(stack)) {
                    StackManeuvers.cancelToOrigin(stack, currentTurn, geometry);
                    activeModifiers.deleteByStackIdAndModifierSource(stack.getId(), ModifierSource.ORDER);
                    events.add(new ManeuverEvent(ManeuverEvent.Type.BOMBING_CANCELLED, stack.getId(), null));
                }
                continue;
            }
            if (type.getBehavior() == OrderBehavior.WITHDRAW) {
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
            if (Bombing.is(type)) {
                bombing(stack, resolved, currentTurn, geometry, events);
                continue;
            }
            startMission(stack, type, resolved.percent(), resolved.targetZone(), resolved.throttle(), currentTurn,
                    geometry, events);
        }
        return events;
    }

    /**
     * Bombardeo (Bombing): sin munición de torpedo, la orden se anula; con el torpedo aún sin listo, la orden se queda
     * dada para el tick siguiente (espera); listo, sale ese mismo tick hacia la zona anterior a la del objetivo.
     */
    private void bombing(BattleStack stack, ResolvedOrder resolved, int currentTurn, ZoneGeometry geometry,
                         List<ManeuverEvent> events) {
        ShipClassWeapon torpedo = Bombing.strikeSlot(loadouts.findByShipClassId(stack.getShipClass().getId()));
        if (Bombing.torpedoDry(stack, torpedo)) {
            events.add(new ManeuverEvent(ManeuverEvent.Type.BOMBING_NO_TORPEDO, stack.getId(), null));
            return;
        }
        if (!Bombing.torpedoReady(stack, torpedo, currentTurn)) {
            carryOrder(stack, resolved, currentTurn + 1);
            events.add(new ManeuverEvent(ManeuverEvent.Type.BOMBING_WAITING, stack.getId(), null));
            return;
        }
        BattleStack target = resolved.targetStack();
        stack.setMissionTargetId(target.getId());
        int destination = Bombing.destination(stack, StackManeuvers.zoneAt(target, currentTurn));
        launch(stack, resolved.orderType(), destination, null, currentTurn, geometry, events);
    }

    /** La orden se queda dada para el tick siguiente (si el jugador no ha dado ya otra para él). */
    private void carryOrder(BattleStack stack, ResolvedOrder resolved, int nextTurn) {
        Long battleId = stack.getSide().getBattle().getId();
        boolean given = orders.findByStackSideBattleIdAndTurnNumber(battleId, nextTurn).stream()
                .anyMatch(o -> o.getStack().getId().equals(stack.getId()));
        if (given) {
            return;
        }
        BattleOrder next = new BattleOrder();
        next.setStack(stack);
        next.setOrderType(resolved.orderType());
        next.setTurnNumber(nextTurn);
        next.setCommitmentPercent(resolved.percent());
        next.setTargetStack(resolved.targetStack());
        next.setTargetZone(resolved.targetZone());
        next.setThrottle(resolved.throttle());
        next.setOrderSource(resolved.source());
        orders.save(next);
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

    private void startMission(BattleStack stack, OrderType type, int percent, Integer chosenZone,
                              Integer chosenThrottle, int currentTurn, ZoneGeometry geometry, List<ManeuverEvent> events) {
        BattleStack mover = splitOff(stack, percent, events);   // el padre se queda en HOLD
        int destination = StackManeuvers.missionDestination(mover, type, chosenZone);
        launch(mover, type, destination, chosenThrottle, currentTurn, geometry, events);
    }

    /** Sale hacia un destino ya decidido (el grupo entero: para una parte, antes se divide). */
    private void launch(BattleStack mover, OrderType type, int destination, Integer chosenThrottle,
                        int currentTurn, ZoneGeometry geometry, List<ManeuverEvent> events) {
        if (StackManeuvers.locksControlsOnLaunch(type)) {
            // Controles de la misión: postquemadores y maniobras de emergencia apagados (viaja a la marcha de la orden).
            mover.setAfterburners(false);
            mover.setEmergencyManeuvers(false);
        }
        int travel = destination == mover.getZoneIndex() && StackManeuvers.position(mover, geometry) == geometry.center(destination)
                ? 0
                : geometry.travelTurnsFrom(StackManeuvers.position(mover, geometry), destination,
                        StackManeuvers.missionSpeed(mover, type, chosenThrottle));

        StackManeuvers.startMission(mover, type, destination, travel, currentTurn);
        mover.setMissionThrottle(chosenThrottle);
        // Las bonificaciones de destino (OrderTypeModifier.onStation) valen desde que
        // llega hasta que emprende el regreso; las demás, toda la misión.
        int arrival = currentTurn + travel;
        int stationLast = StackManeuvers.stationLastTurn(type, travel, currentTurn);
        int missionLast = StackManeuvers.missionLastTurn(type, travel, currentTurn);
        for (OrderTypeModifier m : orderModifiers.findByOrderTypeId(type.getId())) {
            boolean onStation = m.isOnStation();
            saveOrderModifier(mover, type, m, onStation ? arrival : 0, onStation ? stationLast : missionLast);
        }
        events.add(new ManeuverEvent(ManeuverEvent.Type.MISSION_STARTED, mover.getId(), null));
    }

    // ---------- Tras el combate: misiones fracasadas ----------

    /** Las misiones fracasadas (reconocimiento atacado) se retiran como con la orden WITHDRAW (en tránsito, a la zona anterior a su origen). */
    @Transactional
    public List<ManeuverEvent> failMissions(Collection<BattleStack> failed, int currentTurn, ZoneGeometry geometry) {
        List<ManeuverEvent> events = new ArrayList<>();
        for (BattleStack s : failed) {
            // También de vuelta: el que fracasa al regresar se retira para escapar.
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
     * Copia un modificador de la orden al grupo que la ejecuta (así cambiar el catálogo no altera misiones en curso).
     * Caduca solo con expiresAtTurn; si la misión se cancela, se borra.
     */
    private void saveOrderModifier(BattleStack mover, OrderType type, OrderTypeModifier m, int firstTurn, int lastTurn) {
        BattleActiveModifier copy = new BattleActiveModifier();
        copy.setSide(mover.getSide());
        copy.setStack(mover);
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

    /** geometry: para el regreso rápido (null en los tests que no lo usan: vuelve al ritmo de la ida). */
    @Transactional
    public List<ManeuverEvent> advanceMissions(Collection<BattleStack> battleStacks, int nextTurn,
                                               ZoneGeometry geometry) {
        List<ManeuverEvent> events = new ArrayList<>();
        for (BattleStack s : battleStacks) {
            if (s.getMissionPhase() == MissionPhase.NONE) {
                continue;
            }
            boolean emergency = StackManeuvers.inEmergencyWithdrawal(s);
            // el bombardeo cancelado vuelve sin enfriamiento (Bombing)
            boolean cancelledBombing = StackManeuvers.cancelled(s) && Bombing.is(s.getMissionOrder());
            MissionOutcome outcome = StackManeuvers.advance(s, nextTurn, geometry);
            switch (outcome.kind()) {
                case ARRIVED -> events.add(new ManeuverEvent(ManeuverEvent.Type.ARRIVED, s.getId(), null));
                case RETURN_STARTED -> {
                    startReturn(s);
                    events.add(new ManeuverEvent(ManeuverEvent.Type.RETURN_STARTED, s.getId(), null));
                }
                case FINISHED -> {
                    if (!cancelledBombing) {
                        applyCooldown(s, outcome.finishedOrder(), nextTurn);
                    }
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
     * Vuelta de una misión cumplida en manos del jugador: empieza con los controles que fija cada misión
     * (Reconnaissance.startReturn, Bombing.startReturn), que el jugador ya puede cambiar.
     */
    private static void startReturn(BattleStack s) {
        if (Reconnaissance.is(s.getMissionOrder())) {
            Reconnaissance.startReturn(s);
        } else if (Bombing.is(s.getMissionOrder())) {
            Bombing.startReturn(s);
        }
    }

    // ---------- Tras el combate: bombardeo ----------

    /** Bombardeos detectados en la ida: suben a su marcha de detectado y combaten (StackManeuvers.bombingDetected). */
    @Transactional
    public List<ManeuverEvent> detectMissions(Collection<BattleStack> detected, int currentTurn,
                                              ZoneGeometry geometry) {
        List<ManeuverEvent> events = new ArrayList<>();
        for (BattleStack s : detected) {
            if (Bombing.outbound(s) && !Bombing.detected(s)) {
                StackManeuvers.bombingDetected(s, currentTurn, geometry);
                events.add(new ManeuverEvent(ManeuverEvent.Type.BOMBING_DETECTED, s.getId(), null));
            }
        }
        return events;
    }

    /**
     * Resultado del ataque de los bombardeos que atacaban este tick: cumplido si lanzó el torpedo a su objetivo
     * (struckIds); si no, no cumplido. Los dos vuelven igual (advanceMissions).
     */
    public List<ManeuverEvent> strikeResults(Collection<BattleStack> survivors, java.util.Set<Long> struckIds) {
        List<ManeuverEvent> events = new ArrayList<>();
        for (BattleStack s : survivors) {
            if (Bombing.striking(s)) {
                events.add(new ManeuverEvent(struckIds.contains(s.getId())
                        ? ManeuverEvent.Type.BOMBING_STRUCK : ManeuverEvent.Type.BOMBING_MISSED, s.getId(), null));
            }
        }
        return events;
    }

    /**
     * Las fijaciones conseguidas con una bonificación de adquisición de la orden no se heredan: al terminar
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
