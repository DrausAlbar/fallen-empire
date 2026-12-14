package com.microgames.fallenempire.battle.maneuvers;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.combat.InfoFormulas;
import com.microgames.fallenempire.battle.entities.BattleActiveModifier;
import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleCooldown;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.ModifierSource;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.OrderTypeModifier;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.orders.ResolvedOrder;
import com.microgames.fallenempire.battle.repository.BattleActiveModifierRepository;
import com.microgames.fallenempire.battle.repository.BattleAcquisitionRepository;
import com.microgames.fallenempire.battle.repository.BattleCooldownRepository;
import com.microgames.fallenempire.battle.repository.BattleStackRepository;
import com.microgames.fallenempire.battle.repository.BattleVisibilityRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeModifierRepository;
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
    private final OrderTypeModifierRepository orderModifiers;
    private final BattleActiveModifierRepository activeModifiers;
    private final BattleAcquisitionRepository acquisitions;

    public OrderExecutionService(BattleStackRepository stacks,
                                 BattleCooldownRepository cooldowns,
                                 BattleVisibilityRepository visibilities,
                                 OrderTypeModifierRepository orderModifiers,
                                 BattleActiveModifierRepository activeModifiers,
                                 BattleAcquisitionRepository acquisitions) {
        this.acquisitions = acquisitions;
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
            if (type.getBehavior() == OrderBehavior.FALL_BACK) {
                int zone = resolved.targetZone() != null
                        ? resolved.targetZone()
                        : StackManeuvers.defaultRetreatZone(stack);
                if (StackManeuvers.canCancelMission(stack)) {
                    StackManeuvers.cancelMission(stack, zone, currentTurn, geometry);
                    activeModifiers.deleteByStackIdAndModifierSource(stack.getId(), ModifierSource.ORDER);
                    events.add(new ManeuverEvent(ManeuverEvent.Type.MISSION_CANCELLED, stack.getId(), null));
                } else {
                    retreat(stack, resolved.percent(), zone, currentTurn, geometry, events);
                }
                continue;
            }
            startMission(stack, type, resolved.percent(), resolved.targetStack(), currentTurn, geometry, events);
        }
        return events;
    }

    /** Repliegue desde la posición: la parte comprometida se separa y se retira a la zona elegida. */
    private void retreat(BattleStack stack, int percent, int zone, int currentTurn, ZoneGeometry geometry,
                         List<ManeuverEvent> events) {
        BattleStack mover = splitOff(stack, percent, events);
        StackManeuvers.retreat(mover, zone, currentTurn, geometry);
        events.add(new ManeuverEvent(ManeuverEvent.Type.RETREAT_STARTED, mover.getId(), null));
    }

    /** Separa las naves comprometidas en un grupo nuevo (el resto se queda en HOLD). Sin división, el mismo grupo. */
    private BattleStack splitOff(BattleStack stack, int percent, List<ManeuverEvent> events) {
        int sent = BattleRules.shipsSent(stack.getShipCount(), percent);
        if (sent >= stack.getShipCount()) {
            return stack;
        }
        BattleStack child = StackManeuvers.split(stack, sent);
        stacks.save(child);
        copyCooldowns(stack, child);
        copyVisibility(stack, child);
        events.add(new ManeuverEvent(ManeuverEvent.Type.SPLIT, stack.getId(), child.getId()));
        return child;
    }

    private void startMission(BattleStack stack, OrderType type, int percent, BattleStack target, int currentTurn,
                              ZoneGeometry geometry, List<ManeuverEvent> events) {
        BattleStack mover = splitOff(stack, percent, events);   // el padre se queda en HOLD

        SideRole role = mover.getSide().getSideRole();
        BattleStack strikeTarget = type.getBehavior() == OrderBehavior.STRIKE ? target : null;
        // Incursión: va a la zona donde está ahora su objetivo. El resto: el desplazamiento de la orden.
        int destination = strikeTarget != null
                ? strikeTarget.getZoneIndex()
                : BattleRules.destinationZone(role, mover.getZoneIndex(), type.getZoneOffset());
        int travel = destination == mover.getZoneIndex()
                ? 0
                : geometry.travelTurns(mover.getZoneIndex(), destination, mover.getShipClass().getSpeed());

        StackManeuvers.startMission(mover, type, destination, travel, currentTurn);
        if (strikeTarget != null) {
            mover.setMissionTargetId(strikeTarget.getId());
        }
        copyOrderModifiers(mover, type, StackManeuvers.missionLastTurn(type, travel, currentTurn));
        if (type.isCovert()) {
            loseTrack(mover);
        }
        events.add(new ManeuverEvent(ManeuverEvent.Type.MISSION_STARTED, mover.getId(), null));
    }

    /** Misión encubierta: el grupo que sale se escabulle y el enemigo pierde su pista (información al suelo). */
    private void loseTrack(BattleStack mover) {
        for (BattleVisibility v : visibilities.findByTargetStackId(mover.getId())) {
            v.setInfo(InfoFormulas.INFO_FLOOR);
            v.setVisibilityLevel(InfoFormulas.level(InfoFormulas.INFO_FLOOR));
            v.setLastZone(mover.getZoneIndex());
            v.setRevealedUntilTurn(0);
            visibilities.save(v);
        }
    }

    // ---------- Tras el combate: misiones fracasadas ----------

    /** Las misiones encubiertas detectadas se repliegan como con la orden FALL_BACK. */
    @Transactional
    public List<ManeuverEvent> failMissions(Collection<BattleStack> failed, int currentTurn, ZoneGeometry geometry) {
        List<ManeuverEvent> events = new ArrayList<>();
        for (BattleStack s : failed) {
            if (s.getMissionPhase() == MissionPhase.NONE || s.getMissionPhase() == MissionPhase.RETURNING) {
                continue;
            }
            StackManeuvers.cancelMission(s, currentTurn, geometry);
            activeModifiers.deleteByStackIdAndModifierSource(s.getId(), ModifierSource.ORDER);
            events.add(new ManeuverEvent(ManeuverEvent.Type.MISSION_FAILED, s.getId(), null));
        }
        return events;
    }

    /**
     * Copia los modificadores de la orden al grupo que la ejecuta (así cambiar el catálogo no altera misiones en curso).
     * Caducan solos con expiresAtTurn; si la misión se cancela, se borran.
     */
    private void copyOrderModifiers(BattleStack mover, OrderType type, int lastTurn) {
        for (OrderTypeModifier m : orderModifiers.findByOrderTypeId(type.getId())) {
            BattleActiveModifier copy = new BattleActiveModifier();
            copy.setSide(mover.getSide());
            copy.setStack(mover);
            copy.setModifierSource(ModifierSource.ORDER);
            copy.setSourceCode(type.getCode());
            copy.setShipClass(m.getShipClass());
            copy.setStat(m.getStat());
            copy.setOperation(m.getOperation());
            copy.setAmount(m.getAmount());
            copy.setExpiresAtTurn(lastTurn);
            activeModifiers.save(copy);
        }
    }

    // ---------- Final del turno: avanzar misiones ----------

    @Transactional
    public List<ManeuverEvent> advanceMissions(Collection<BattleStack> battleStacks, int nextTurn) {
        List<ManeuverEvent> events = new ArrayList<>();
        for (BattleStack s : battleStacks) {
            if (s.getMissionPhase() == MissionPhase.NONE) {
                continue;
            }
            MissionOutcome outcome = StackManeuvers.advance(s, nextTurn);
            switch (outcome.kind()) {
                case ARRIVED -> events.add(new ManeuverEvent(ManeuverEvent.Type.ARRIVED, s.getId(), null));
                case RETURN_STARTED -> events.add(new ManeuverEvent(ManeuverEvent.Type.RETURN_STARTED, s.getId(), null));
                case FINISHED -> {
                    applyCooldown(s, outcome.finishedOrder(), nextTurn);
                    events.add(new ManeuverEvent(ManeuverEvent.Type.MISSION_ENDED, s.getId(), null));
                }
                default -> { }
            }
        }
        return events;
    }

    // ---------- Cooldowns y visibilidad ----------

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
            copy.setVisibilityLevel(v.getVisibilityLevel());
            copy.setInfo(v.getInfo());
            copy.setLastZone(v.getLastZone());
            copy.setRevealedUntilTurn(v.getRevealedUntilTurn());
            visibilities.save(copy);
        }
    }

    /**
     * Al unir, el enemigo conserva lo que mejor conocía de los dos grupos: la mayor información y el revelado más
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
                r.setLastZone(receptor.getZoneIndex());
            }
            if (c.getInfo() > r.getInfo()) {
                r.setInfo(c.getInfo());
                r.setVisibilityLevel(c.getVisibilityLevel());
            }
            r.setRevealedUntilTurn(Math.max(r.getRevealedUntilTurn(), c.getRevealedUntilTurn()));
            visibilities.save(r);
        }
    }

    /**
     * Fijaciones de blanco: el grupo unido conserva la mejor de las dos sobre cada enemigo, y cada enemigo la mejor
     * que tenía sobre cualquiera de los dos (fusionar no sirve para que el enemigo pierda la fijación).
     */
    private void mergeAcquisitions(BattleStack contributor, BattleStack receptor) {
        Map<Long, BattleAcquisition> ownByTarget = new HashMap<>();
        for (BattleAcquisition a : acquisitions.findByAttackerStackId(receptor.getId())) {
            ownByTarget.put(a.getTargetStack().getId(), a);
        }
        for (BattleAcquisition c : acquisitions.findByAttackerStackId(contributor.getId())) {
            BattleAcquisition r = ownByTarget.get(c.getTargetStack().getId());
            if (r == null) {
                r = new BattleAcquisition();
                r.setAttackerStack(receptor);
                r.setTargetStack(c.getTargetStack());
            }
            r.setProgress(Math.max(r.getProgress(), c.getProgress()));
            acquisitions.save(r);
        }

        Map<Long, BattleAcquisition> enemyByAttacker = new HashMap<>();
        for (BattleAcquisition a : acquisitions.findByTargetStackId(receptor.getId())) {
            enemyByAttacker.put(a.getAttackerStack().getId(), a);
        }
        for (BattleAcquisition c : acquisitions.findByTargetStackId(contributor.getId())) {
            BattleAcquisition r = enemyByAttacker.get(c.getAttackerStack().getId());
            if (r == null) {
                r = new BattleAcquisition();
                r.setAttackerStack(c.getAttackerStack());
                r.setTargetStack(receptor);
            }
            r.setProgress(Math.max(r.getProgress(), c.getProgress()));
            acquisitions.save(r);
        }
    }
}
