package com.microgames.fallenempire.battle.orders;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;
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
        Integer retreatZone = fallBack ? (targetZone != null ? targetZone : StackManeuvers.defaultRetreatZone(stack))
                : null;

        // 1. Un grupo ocupado solo admite la retirada (cancelar la misión, a la zona anterior a su origen), y solo en
        //    la ida o en destino: de vuelta, replegándose o en retirada no se puede cambiar nada.
        boolean withdraw = behavior == OrderBehavior.WITHDRAW;
        if (stack.getStatus() != StackStatus.IN_POSITION) {
            return withdraw && StackManeuvers.canCancelMission(stack)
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

        // 6. Porcentaje: una de las opciones y sin superar el máximo de la orden.
        boolean reinforce = behavior == OrderBehavior.REINFORCE;
        if (!BattleRules.isCommitmentOption(percent)
                || percent > type.getCommitmentPercent()
                || (reinforce && percent != 100)) {
            return Optional.of(OrderRejection.PERCENT_INVALID);
        }

        // 7. Dividir crea un grupo nuevo: respeta el tope del bando.
        boolean splits = BattleRules.shipsSent(stack.getShipCount(), percent) < stack.getShipCount();
        if (splits && ctx.sideGroupCount() >= BattleRules.MAX_GROUPS_PER_SIDE) {
            return Optional.of(OrderRejection.GROUP_LIMIT);
        }

        // 8. Destino dentro del campo (0-8). El repliegue va a una zona de su retaguardia; la incursión, a la zona
        //    del objetivo (paso 10).
        if (fallBack) {
            if (!StackManeuvers.isValidRetreatZone(stack, retreatZone)) {
                return Optional.of(OrderRejection.RETREAT_ZONE_INVALID);
            }
        } else if (type.getZoneOffset() != 0 && behavior != OrderBehavior.STRIKE) {
            int destination = BattleRules.destinationZone(role, stack.getZoneIndex(), type.getZoneOffset());
            if (!BattleRules.isValidZone(destination)) {
                return Optional.of(OrderRejection.INVALID_DESTINATION);
            }
            // Destino a elegir (reconocimiento: 1 o 2 zonas adelante); sin elección, el de su desplazamiento.
            if (StackManeuvers.hasDestinationChoice(type) && targetZone != null
                    && !StackManeuvers.missionDestinations(stack, type).contains(targetZone)) {
                return Optional.of(OrderRejection.INVALID_DESTINATION);
            }
        }

        // 9. Reforzar: el receptor debe ser un grupo propio, de la misma clase y zona, libre y sin más orden que HOLD.
        if (reinforce && !validReinforceTarget(stack, targetStack, ctx)) {
            return Optional.of(OrderRejection.TARGET_INVALID);
        }

        // 10. Incursión: el objetivo debe ser un grupo enemigo con la posición fijada (nivel 1 o más).
        if (behavior == OrderBehavior.STRIKE && !validStrikeTarget(stack, targetStack, ctx)) {
            return Optional.of(OrderRejection.STRIKE_TARGET_INVALID);
        }

        return Optional.empty();
    }

    private boolean classAllowed(ShipClass shipClass, OrderType type) {
        if (type.getAllowedClasses().isEmpty()) {
            return true;
        }
        return type.getAllowedClasses().stream().anyMatch(c -> c.getId().equals(shipClass.getId()));
    }

    private boolean validStrikeTarget(BattleStack stack, BattleStack target, OrderContext ctx) {
        return target != null
                && target.getShipCount() > 0
                && !target.getSide().getId().equals(stack.getSide().getId())
                && BattleRules.isValidZone(target.getZoneIndex())
                && ctx.enemyLevel(target.getId()) >= 1;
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
}
