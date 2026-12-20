package com.microgames.fallenempire.battle.orders;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;

/**
 * Datos de un bando necesarios para validar sus órdenes en un turno. Se construye una vez por bando y turno,
 * cargando los datos de golpe (sin consultas dentro del bucle de grupos).
 *
 * @param currentTurn          turno que se está resolviendo
 * @param cooldownsByStack     stackId -> (orderTypeId -> primer turno en que vuelve a estar disponible)
 * @param reinforcingStackIds  grupos que PIDIERON reforzar a otro este turno (sin validar, criterio conservador)
 * @param sideGroupCount       número actual de grupos del bando
 * @param hold                 orden HOLD, último recurso garantizado
 * @param randomPool           órdenes con inRandomPool, ordenadas por id para que el azar sea reproducible
 * @param enemyIntel           stackId enemigo -> inteligencia (0-100) que tiene este bando de él
 * @param committedStackIds    grupos con una orden pedida este turno distinta de HOLD (no pueden recibir refuerzos)
 * @param reinforcedStackIds   grupos a los que otro pidió reforzar este turno (solo pueden mantener posición)
 * @param exposureInfo         stackId propio -> inteligencia (0-100) que tiene el ENEMIGO de él
 * @param knownEnemyZones      zonas donde este bando tiene contactos enemigos (vistos, recordados y fantasmas):
 *                             el alcance del reconocimiento (KnownContacts)
 */
public record OrderContext(
        int currentTurn,
        Map<Long, Map<Long, Integer>> cooldownsByStack,
        Set<Long> reinforcingStackIds,
        int sideGroupCount,
        OrderType hold,
        List<OrderType> randomPool,
        Map<Long, Double> enemyIntel,
        Set<Long> committedStackIds,
        Set<Long> reinforcedStackIds,
        Map<Long, Double> exposureInfo,
        Set<Integer> knownEnemyZones) {

    public OrderContext {
        knownEnemyZones = knownEnemyZones == null ? Set.of() : knownEnemyZones;
    }

    public OrderContext(int currentTurn, Map<Long, Map<Long, Integer>> cooldownsByStack, Set<Long> reinforcingStackIds,
                        int sideGroupCount, OrderType hold, List<OrderType> randomPool,
                        Map<Long, Double> enemyIntel, Set<Long> committedStackIds, Set<Long> reinforcedStackIds,
                        Map<Long, Double> exposureInfo) {
        this(currentTurn, cooldownsByStack, reinforcingStackIds, sideGroupCount, hold, randomPool, enemyIntel,
                committedStackIds, reinforcedStackIds, exposureInfo, Set.of());
    }

    public OrderContext(int currentTurn, Map<Long, Map<Long, Integer>> cooldownsByStack, Set<Long> reinforcingStackIds,
                        int sideGroupCount, OrderType hold, List<OrderType> randomPool,
                        Map<Long, Double> enemyIntel, Set<Long> committedStackIds, Set<Long> reinforcedStackIds) {
        this(currentTurn, cooldownsByStack, reinforcingStackIds, sideGroupCount, hold, randomPool, enemyIntel,
                committedStackIds, reinforcedStackIds, Map.of());
    }

    public OrderContext(int currentTurn, Map<Long, Map<Long, Integer>> cooldownsByStack, Set<Long> reinforcingStackIds,
                        int sideGroupCount, OrderType hold, List<OrderType> randomPool,
                        Map<Long, Double> enemyIntel) {
        this(currentTurn, cooldownsByStack, reinforcingStackIds, sideGroupCount, hold, randomPool, enemyIntel,
                Set.of(), Set.of());
    }

    /** Grupos con una orden pedida distinta de HOLD y grupos que van a recibir un refuerzo, según las órdenes pedidas. */
    public static Set<Long> committed(Collection<BattleOrder> requested) {
        Set<Long> ids = new HashSet<>();
        for (BattleOrder o : requested) {
            if (o.getOrderType().getBehavior() != OrderBehavior.HOLD) {
                ids.add(o.getStack().getId());
            }
        }
        return ids;
    }

    public static Set<Long> reinforced(Collection<BattleOrder> requested) {
        Set<Long> ids = new HashSet<>();
        for (BattleOrder o : requested) {
            OrderBehavior b = o.getOrderType().getBehavior();
            // El receptor de un refuerzo queda ocupado: solo mantiene posición (el de una transferencia de energía, no).
            if (b == OrderBehavior.REINFORCE && o.getTargetStack() != null) {
                ids.add(o.getTargetStack().getId());
            }
        }
        return ids;
    }

    public int availableFromTurn(Long stackId, Long orderTypeId) {
        return cooldownsByStack.getOrDefault(stackId, Map.of()).getOrDefault(orderTypeId, 0);
    }

    /** Nivel de inteligencia que tiene este bando de un grupo enemigo; sin dato, furtivo. */
    public IntelLevel enemyLevel(Long stackId) {
        return IntelLevel.of(enemyIntel.getOrDefault(stackId, 0.0));
    }

    /** Lo que el enemigo sabe de un grupo propio (0-100); sin dato, 0 (furtivo). */
    public double exposureInfo(Long stackId) {
        return exposureInfo.getOrDefault(stackId, 0.0);
    }
}
