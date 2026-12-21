package com.microgames.fallenempire.battle.maneuvers;

import com.microgames.fallenempire.battle.rules.ZoneGeometry;
import com.microgames.fallenempire.battle.missions.common.MissionOutcome;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import com.microgames.fallenempire.battle.missions.common.Retreat;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import com.microgames.fallenempire.battle.orders.SplitMerge;
import com.microgames.fallenempire.battle.orders.execution.OrderCooldowns;
import com.microgames.fallenempire.battle.orders.execution.StackStateTransfer;
import com.microgames.fallenempire.battle.missions.bombing.Bombing;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.entities.BattleActiveModifier;
import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.repository.BattleOrderRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.ModifierSource;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.OrderTypeModifier;
import com.microgames.fallenempire.battle.orders.ResolvedOrder;
import com.microgames.fallenempire.battle.repository.BattleActiveModifierRepository;
import com.microgames.fallenempire.battle.repository.BattleAcquisitionRepository;
import com.microgames.fallenempire.battle.repository.BattleStackRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeModifierRepository;
import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.missions.common.MissionRules;

/**
 * Ejecuta las órdenes ya resueltas (OrderResolver) y hace avanzar las misiones.
 * Lo llamará el resolvedor de turnos, dentro de su transacción, en este orden:
 *   1. applyReinforcements   2. applyOrders   ...disparos...   N. advanceMissions
 * La lógica sobre los grupos está en MissionLifecycle; aquí solo hay persistencia.
 */
@Service
public class OrderExecutionService {

    /** Grupo y orden efectiva que le toca este turno. */
    public record Assignment(BattleStack stack, ResolvedOrder order) {
    }

    private final BattleStackRepository stacks;
    private final OrderTypeModifierRepository orderModifiers;
    private final BattleActiveModifierRepository activeModifiers;
    private final BattleAcquisitionRepository acquisitions;
    private final BattleOrderRepository orders;
    private final ShipClassWeaponRepository loadouts;
    private final OrderCooldowns orderCooldowns;
    private final StackStateTransfer transfer;

    public OrderExecutionService(BattleStackRepository stacks,
                                 OrderTypeModifierRepository orderModifiers,
                                 BattleActiveModifierRepository activeModifiers,
                                 BattleAcquisitionRepository acquisitions,
                                 BattleOrderRepository orders,
                                 ShipClassWeaponRepository loadouts,
                                 OrderCooldowns orderCooldowns,
                                 StackStateTransfer transfer) {
        this.stacks = stacks;
        this.orderModifiers = orderModifiers;
        this.activeModifiers = activeModifiers;
        this.acquisitions = acquisitions;
        this.orders = orders;
        this.loadouts = loadouts;
        this.orderCooldowns = orderCooldowns;
        this.transfer = transfer;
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

            transfer.onMerge(contributor, receptor);
            SplitMerge.merge(receptor, contributor);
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
                if (MissionLifecycle.canCancelMission(stack)) {
                    MissionLifecycle.cancelToOrigin(stack, currentTurn, geometry);
                    activeModifiers.deleteByStackIdAndModifierSource(stack.getId(), ModifierSource.ORDER);
                    events.add(new ManeuverEvent(ManeuverEvent.Type.BOMBING_CANCELLED, stack.getId(), null));
                }
                continue;
            }
            if (type.getBehavior() == OrderBehavior.WITHDRAW) {
                // Retirada: cancela la misión y vuelve, sin disparar, a la zona anterior a su origen.
                if (MissionLifecycle.canCancelMission(stack)) {
                    forgetBoostedLocks(stack, stack.getMissionOrder());
                    orderCooldowns.pending(stack, stack.getMissionOrder());
                    Retreat.cancelMission(stack, Retreat.defaultRetreatZone(stack), currentTurn, geometry);
                    orderCooldowns.withdrawPenaltyIfStopped(stack, currentTurn);
                    activeModifiers.deleteByStackIdAndModifierSource(stack.getId(), ModifierSource.ORDER);
                    events.add(new ManeuverEvent(ManeuverEvent.Type.MISSION_CANCELLED, stack.getId(), null));
                }
                continue;
            }
            if (type.getBehavior() == OrderBehavior.FALL_BACK) {
                // Repliegue controlado desde la posición, a la zona elegida.
                int zone = resolved.targetZone() != null
                        ? resolved.targetZone()
                        : Retreat.defaultRetreatZone(stack);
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
        int destination = Bombing.destination(stack, Movement.zoneAt(target, currentTurn));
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
        Retreat.retreat(mover, zone, currentTurn, geometry);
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
        BattleStack child = SplitMerge.split(stack, sent);
        stacks.save(child);
        transfer.onSplit(stack, child);
        events.add(new ManeuverEvent(ManeuverEvent.Type.SPLIT, stack.getId(), child.getId()));
        return child;
    }

    private void startMission(BattleStack stack, OrderType type, int percent, Integer chosenZone,
                              Integer chosenThrottle, int currentTurn, ZoneGeometry geometry, List<ManeuverEvent> events) {
        BattleStack mover = splitOff(stack, percent, events);   // el padre se queda en HOLD
        int destination = MissionLifecycle.missionDestination(mover, type, chosenZone);
        launch(mover, type, destination, chosenThrottle, currentTurn, geometry, events);
    }

    /** Sale hacia un destino ya decidido (el grupo entero: para una parte, antes se divide). */
    private void launch(BattleStack mover, OrderType type, int destination, Integer chosenThrottle,
                        int currentTurn, ZoneGeometry geometry, List<ManeuverEvent> events) {
        if (MissionLifecycle.locksControlsOnLaunch(type)) {
            // Controles de la misión: postquemadores y maniobras de emergencia apagados (viaja a la marcha de la orden).
            mover.setAfterburners(false);
            mover.setEmergencyManeuvers(false);
        }
        int travel = destination == mover.getZoneIndex() && Movement.position(mover, geometry) == geometry.center(destination)
                ? 0
                : geometry.travelTurnsFrom(Movement.position(mover, geometry), destination,
                        Throttle.missionSpeed(mover, type, chosenThrottle));

        MissionLifecycle.startMission(mover, type, destination, travel, currentTurn);
        mover.setMissionThrottle(chosenThrottle);
        // Las bonificaciones de destino (OrderTypeModifier.onStation) valen desde que
        // llega hasta que emprende el regreso; las demás, toda la misión.
        int arrival = currentTurn + travel;
        int stationLast = MissionLifecycle.stationLastTurn(type, travel, currentTurn);
        int missionLast = MissionLifecycle.missionLastTurn(type, travel, currentTurn);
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
            orderCooldowns.pending(s, s.getMissionOrder());
            Retreat.cancelMission(s, currentTurn, geometry);
            orderCooldowns.withdrawPenaltyIfStopped(s, currentTurn);
            activeModifiers.deleteByStackIdAndModifierSource(s.getId(), ModifierSource.ORDER);
            events.add(new ManeuverEvent(ManeuverEvent.Type.MISSION_FAILED, s.getId(), null));
        }
        return events;
    }

    /**
     * Misiones canceladas (el reconocimiento detectado): vuelven a su origen a la marcha de la cancelación, con todo
     * bloqueado (MissionLifecycle.cancelToOrigin). Conservan la orden: su enfriamiento empieza al llegar.
     */
    @Transactional
    public List<ManeuverEvent> cancelMissions(Collection<BattleStack> cancelled, int currentTurn,
                                              ZoneGeometry geometry) {
        List<ManeuverEvent> events = new ArrayList<>();
        for (BattleStack s : cancelled) {
            if (!MissionLifecycle.canCancelMission(s)) {
                continue;
            }
            MissionLifecycle.cancelToOrigin(s, currentTurn, geometry);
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
            boolean emergency = Retreat.inEmergencyWithdrawal(s);
            // el bombardeo cancelado vuelve sin enfriamiento (Bombing)
            boolean cancelledBombing = MissionRules.cancelledWithoutPenalty(s);
            MissionOutcome outcome = MissionLifecycle.advance(s, nextTurn, geometry);
            switch (outcome.kind()) {
                case ARRIVED -> events.add(new ManeuverEvent(ManeuverEvent.Type.ARRIVED, s.getId(), null));
                case RETURN_STARTED -> {
                    startReturn(s);
                    events.add(new ManeuverEvent(ManeuverEvent.Type.RETURN_STARTED, s.getId(), null));
                }
                case FINISHED -> {
                    if (!cancelledBombing) {
                        orderCooldowns.start(s, outcome.finishedOrder(), nextTurn);
                    }
                    // Las bonificaciones de la misión terminan con ella (el regreso rápido puede acabar antes de su caducidad).
                    activeModifiers.deleteByStackIdAndModifierSource(s.getId(), ModifierSource.ORDER);
                    forgetBoostedLocks(s, outcome.finishedOrder());
                    if (emergency) {
                        orderCooldowns.withdrawPenalty(s, nextTurn);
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

    /** Bombardeos detectados en la ida: suben a su marcha de detectado y combaten (Afterburners.bombingDetected). */
    @Transactional
    public List<ManeuverEvent> detectMissions(Collection<BattleStack> detected, int currentTurn,
                                              ZoneGeometry geometry) {
        List<ManeuverEvent> events = new ArrayList<>();
        for (BattleStack s : detected) {
            if (Bombing.outbound(s) && !Bombing.detected(s)) {
                Bombing.onDetected(s, currentTurn, geometry);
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
}
