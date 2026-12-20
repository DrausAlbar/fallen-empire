package com.microgames.fallenempire.battle.orders;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.maneuvers.Reconnaissance;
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
        // Artillería pendiente: el grupo espera su andanada y solo puede mantenerla o retirarse.
        if (StackManeuvers.barragePending(stack, ctx.currentTurn())) {
            return withdraw || behavior == OrderBehavior.HOLD
                    ? Optional.empty()
                    : Optional.of(OrderRejection.BARRAGE_PENDING);
        }
        // Orden con efecto en curso: el grupo la está ejecutando; solo puede mantenerla o cancelarla con la retirada.
        if (StackManeuvers.effectActive(stack, ctx.currentTurn())) {
            return withdraw || behavior == OrderBehavior.HOLD
                    ? Optional.empty()
                    : Optional.of(OrderRejection.EFFECT_ACTIVE);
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

        // 5b. Puntos de mando del bando.
        if (type.getCommandPointCost() > stack.getSide().getCommandPoints()) {
            return Optional.of(OrderRejection.NOT_ENOUGH_COMMAND);
        }

        // 5c. El bombardeo solo sale con el grupo furtivo (el enemigo no lo ve). El reconocimiento, mientras el enemigo
        //     no lo tenga Posicionado: fracasaría en el mismo tick, porque el sigilo no borra lo que sabe.
        double exposure = ctx.exposureInfo(stack.getId());
        if (type.isCovertStrike() && IntelLevel.reached(exposure, IntelLevel.CONTACT)) {
            return Optional.of(OrderRejection.NOT_HIDDEN);
        }
        if (type.isCovert() && IntelLevel.reached(exposure, IntelLevel.ANALYZING)) {
            return Optional.of(OrderRejection.DETECTED);
        }

        // 5c'. Reconocimiento: sale solo si el enemigo no lo ve y con combustible para escapar (Reconnaissance).
        if (Reconnaissance.is(type)) {
            if (!Reconnaissance.hidden(exposure)) {
                return Optional.of(OrderRejection.EXPOSED);
            }
            if (!Reconnaissance.enoughFuel(stack)) {
                return Optional.of(OrderRejection.LOW_FUEL);
            }
        }

        // 5d. Las órdenes que atacan en destino (bombardeo) esperan a que el arma de distancia (torpedos) esté lista:
        //     el enfriamiento de la orden es el de esa arma.
        if (type.isCovertStrike() && stack.getSlot2ReadyAtTurn() > ctx.currentTurn()) {
            return Optional.of(OrderRejection.WEAPON_RELOADING);
        }

        // 6. Las órdenes van con el grupo entero: para mandar una parte, primero se divide (BattleOrderService.splitGroup).
        boolean reinforce = behavior == OrderBehavior.REINFORCE;
        if (percent != BattleRules.WHOLE_GROUP_PERCENT) {
            return Optional.of(OrderRejection.PERCENT_INVALID);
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
        }
        // Destino o zona objetivo a elegir (reconocimiento: 1 o 2 zonas adelante; fuego de apoyo: su zona o la
        // siguiente); sin elección, el de su desplazamiento.
        if (!fallBack && StackManeuvers.hasDestinationChoice(type) && targetZone != null
                && !StackManeuvers.missionDestinations(stack, type).contains(targetZone)) {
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

        // 10. Incursión: el objetivo debe ser un grupo enemigo con la posición fijada (nivel 1 o más).
        if (behavior == OrderBehavior.STRIKE && !validStrikeTarget(stack, targetStack, ctx)) {
            return Optional.of(OrderRejection.STRIKE_TARGET_INVALID);
        }

        // 11. Transferir energía: a otro grupo propio vivo, en su zona o a 1 zona.
        if (behavior == OrderBehavior.ENERGY_TRANSFER
                && !validTransferTarget(stack, targetStack, ctx)) {
            return Optional.of(OrderRejection.TRANSFER_TARGET_INVALID);
        }

        return Optional.empty();
    }

    /** Órdenes que siempre usan el grupo entero (100 %). */
    public static boolean wholeGroup(OrderBehavior behavior) {
        return behavior == OrderBehavior.REINFORCE || behavior == OrderBehavior.EFFECT
                || behavior == OrderBehavior.BARRAGE || behavior == OrderBehavior.ENERGY_TRANSFER;
    }

    /**
     * Destino válido de la transferencia de energía: otro grupo propio vivo, en su zona o a 1 zona (donde esté de paso,
     * si viaja), con o sin orden; no uno que se esté uniendo a otro grupo. El receptor no queda ocupado.
     */
    public static boolean validTransferTarget(BattleStack stack, BattleStack target, OrderContext ctx) {
        return target != null
                && !ctx.reinforcingStackIds().contains(target.getId())
                && !target.getId().equals(stack.getId())
                && target.getShipCount() > 0
                && target.getSide().getId().equals(stack.getSide().getId())
                && Math.abs(StackManeuvers.zoneAt(target, ctx.currentTurn()) - stack.getZoneIndex())
                        <= ENERGY_TRANSFER_RANGE_ZONES;
    }

    /** Alcance de la transferencia de energía, en zonas. */
    public static final int ENERGY_TRANSFER_RANGE_ZONES = 1;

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
                && ctx.enemyLevel(target.getId()).atLeast(IntelLevel.ANALYZING);
    }

    private boolean validReinforceTarget(BattleStack stack, BattleStack target, OrderContext ctx) {
        return target != null
                && !target.getId().equals(stack.getId())
                && target.getSide().getId().equals(stack.getSide().getId())
                && target.getShipClass().getId().equals(stack.getShipClass().getId())
                && target.getZoneIndex() == stack.getZoneIndex()
                && target.getStatus() == StackStatus.IN_POSITION
                && !StackManeuvers.barragePending(target, ctx.currentTurn())
                && !StackManeuvers.effectActive(target, ctx.currentTurn())
                && !ctx.reinforcingStackIds().contains(target.getId())
                && !ctx.committedStackIds().contains(target.getId());
    }

    /**
     * Zonas objetivo que puede elegir el grupo para la orden: las del reconocimiento hasta el primer contacto
     * (Reconnaissance.destinations) o, en las demás, las de su desplazamiento (StackManeuvers.missionDestinations).
     */
    public static java.util.List<Integer> destinations(BattleStack stack, OrderType type, OrderContext ctx) {
        return Reconnaissance.is(type)
                ? Reconnaissance.destinations(stack, ctx == null ? java.util.Set.of() : ctx.knownEnemyZones())
                : StackManeuvers.missionDestinations(stack, type);
    }
}
