package com.microgames.fallenempire.battle.orders;

import com.microgames.fallenempire.battle.missions.common.Retreat;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.missions.bombing.Bombing;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Comprueba si un grupo puede ejecutar una orden. No modifica nada y no consulta la BD:
 * todo llega por parámetro (hay que llamarlo dentro de una transacción por las relaciones lazy).
 * Se usa dos veces: al enviar el formulario (para avisar) y al resolver el turno (el estado pudo cambiar).
 */
@Component
public class OrderValidator {

    /** Vacío = válida. El repliegue va a la zona de repliegue por defecto. */
    public Optional<OrderRejection> validate(BattleStack stack, OrderType type, int percent,
                                             BattleStack targetStack, OrderContext ctx) {
        return validate(stack, type, percent, targetStack, null, ctx);
    }

    /** Vacío = válida. targetZone: zona elegida para el repliegue o el destino de la misión (null = el de por defecto). */
    public Optional<OrderRejection> validate(BattleStack stack, OrderType type, int percent,
                                             BattleStack targetStack, Integer targetZone, OrderContext ctx) {
        OrderBehavior behavior = type.getBehavior();
        SideRole role = stack.getSide().getSideRole();
        boolean fallBack = behavior == OrderBehavior.FALL_BACK;
        Integer retreatZone = fallBack ? (targetZone != null ? targetZone : Retreat.defaultRetreatZone(stack))
                : null;

        // 1. Un grupo ocupado solo admite la retirada (cancelar la misión, a la zona anterior a su origen), y solo en
        //    la ida o en destino: de vuelta, replegándose o en retirada no se puede cambiar nada.
        boolean withdraw = behavior == OrderBehavior.WITHDRAW;
        if (stack.getStatus() != StackStatus.IN_POSITION) {
            return withdraw && MissionLifecycle.canCancelMission(stack)
                    ? Optional.empty()
                    : Optional.of(OrderRejection.STACK_BUSY);
        }
        // En posición no hay misión que cancelar: para retroceder está el repliegue.
        if (withdraw) {
            return Optional.of(OrderRejection.NOTHING_TO_CANCEL);
        }

        // 2. HOLD nunca falla.
        if (behavior == OrderBehavior.HOLD) {
            return Optional.empty();
        }

        // 2b. Un grupo que va a recibir refuerzos este turno solo puede mantener posición.
        if (ctx.reinforcedStackIds().contains(stack.getId())) {
            return Optional.of(OrderRejection.RECEIVING_REINFORCEMENT);
        }

        // 3. Clase permitida.
        if (!classAllowed(stack.getShipClass(), type)) {
            return Optional.of(OrderRejection.CLASS_NOT_ALLOWED);
        }

        // 4. Posición de origen (profundidad relativa al bando).
        int depth = BattleRules.depth(role, stack.getZoneIndex());
        if (depth < type.getMinOriginDepth() || depth > type.getMaxOriginDepth()) {
            return Optional.of(OrderRejection.ORIGIN_DEPTH);
        }

        // 5. Enfriamiento del propio grupo.
        if (ctx.availableFromTurn(stack.getId(), type.getId()) > ctx.currentTurn()) {
            return Optional.of(OrderRejection.ON_COOLDOWN);
        }

        // 5b. Reconocimiento: sale solo si el enemigo no lo ve y con combustible para escapar (Reconnaissance).
        double exposure = ctx.exposureInfo(stack.getId());
        if (Reconnaissance.is(type)) {
            if (!Reconnaissance.hidden(exposure)) {
                return Optional.of(OrderRejection.EXPOSED);
            }
            if (!Reconnaissance.enoughFuel(stack)) {
                return Optional.of(OrderRejection.LOW_FUEL);
            }
        }
        // 5c. Bombardeo: en Furtivo, con combustible y un objetivo enemigo con al menos Analizando (Bombing).
        if (Bombing.is(type)) {
            if (!Bombing.hidden(exposure)) {
                return Optional.of(OrderRejection.EXPOSED);
            }
            if (!Bombing.enoughFuel(stack)) {
                return Optional.of(OrderRejection.LOW_FUEL);
            }
            if (!validBombingTarget(stack, targetStack, ctx)) {
                return Optional.of(OrderRejection.BOMBING_TARGET_INVALID);
            }
        }

        // 6. Las órdenes van con el grupo entero: para mandar una parte, primero se divide (BattleOrderService.splitGroup).
        boolean reinforce = behavior == OrderBehavior.REINFORCE;
        if (percent != BattleRules.WHOLE_GROUP_PERCENT) {
            return Optional.of(OrderRejection.PERCENT_INVALID);
        }

        // 8. Destino dentro del campo (0-8). El repliegue va a una zona de su retaguardia.
        if (fallBack) {
            if (!Retreat.isValidRetreatZone(stack, retreatZone)) {
                return Optional.of(OrderRejection.RETREAT_ZONE_INVALID);
            }
        } else if (type.getZoneOffset() != 0) {
            int destination = BattleRules.destinationZone(role, stack.getZoneIndex(), type.getZoneOffset());
            if (!BattleRules.isValidZone(destination)) {
                return Optional.of(OrderRejection.INVALID_DESTINATION);
            }
        }
        // Destino o zona objetivo a elegir (entre zoneOffset y maxZoneOffset); sin elección, el de su desplazamiento.
        if (!fallBack && MissionLifecycle.hasDestinationChoice(type) && targetZone != null
                && !MissionLifecycle.missionDestinations(stack, type).contains(targetZone)) {
            return Optional.of(OrderRejection.INVALID_DESTINATION);
        }
        // El reconocimiento llega, como mucho, a la zona del primer contacto enemigo.
        if (Reconnaissance.is(type) && targetZone != null
                && !Reconnaissance.destinations(stack, ctx.knownEnemyZones()).contains(targetZone)) {
            return Optional.of(OrderRejection.BEYOND_CONTACT);
        }

        // 9. Reforzar: el receptor debe ser un grupo propio, de la misma clase y zona, libre y sin más orden que HOLD.
        if (reinforce && !validReinforceTarget(stack, targetStack, ctx)) {
            return Optional.of(OrderRejection.TARGET_INVALID);
        }

        return Optional.empty();
    }

    /** Órdenes que siempre usan el grupo entero (100 %). */
    public static boolean wholeGroup(OrderBehavior behavior) {
        return behavior == OrderBehavior.REINFORCE;
    }

    private boolean classAllowed(ShipClass shipClass, OrderType type) {
        if (type.getAllowedClasses().isEmpty()) {
            return true;
        }
        return type.getAllowedClasses().stream().anyMatch(c -> c.getId().equals(shipClass.getId()));
    }

    /** Objetivo del bombardeo: un grupo del bando enemigo, vivo, del que se sabe al menos Bombing.TARGET_MIN_LEVEL. */
    private static boolean validBombingTarget(BattleStack stack, BattleStack target, OrderContext ctx) {
        if (target == null || target.getSide() == null || target.getSide().getId().equals(stack.getSide().getId())) {
            return false;
        }
        return Bombing.validTarget(target, ctx.enemyIntel().getOrDefault(target.getId(), 0.0));
    }

    private boolean validReinforceTarget(BattleStack stack, BattleStack target, OrderContext ctx) {
        return target != null
                && !target.getId().equals(stack.getId())
                && target.getSide().getId().equals(stack.getSide().getId())
                && target.getShipClass().getId().equals(stack.getShipClass().getId())
                && target.getZoneIndex() == stack.getZoneIndex()
                && target.getStatus() == StackStatus.IN_POSITION
                && !ctx.reinforcingStackIds().contains(target.getId())
                && !ctx.committedStackIds().contains(target.getId());
    }

    /**
     * Zonas objetivo que puede elegir el grupo para la orden: las del reconocimiento hasta el primer contacto
     * (Reconnaissance.destinations) o, en las demás, las de su desplazamiento (MissionLifecycle.missionDestinations).
     */
    public static java.util.List<Integer> destinations(BattleStack stack, OrderType type, OrderContext ctx) {
        return Reconnaissance.is(type)
                ? Reconnaissance.destinations(stack, ctx == null ? java.util.Set.of() : ctx.knownEnemyZones())
                : MissionLifecycle.missionDestinations(stack, type);
    }
}
