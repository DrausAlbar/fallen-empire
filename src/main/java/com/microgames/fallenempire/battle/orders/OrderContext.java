package com.microgames.fallenempire.battle.orders;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.microgames.fallenempire.battle.combat.InfoFormulas;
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
 * @param enemyLevels          stackId enemigo -> nivel de visibilidad que tiene este bando (0, 1, 2)
 * @param committedStackIds    grupos con una orden pedida este turno distinta de HOLD (no pueden recibir refuerzos)
 * @param reinforcedStackIds   grupos a los que otro pidió reforzar este turno (solo pueden mantener posición)
 * @param exposureInfo         stackId propio -> información (0-100) que tiene el ENEMIGO de él
 */
public record OrderContext(
        int currentTurn,
        Map<Long, Map<Long, Integer>> cooldownsByStack,
        Set<Long> reinforcingStackIds,
        int sideGroupCount,
        OrderType hold,
        List<OrderType> randomPool,
        Map<Long, Integer> enemyLevels,
        Set<Long> committedStackIds,
        Set<Long> reinforcedStackIds,
        Map<Long, Double> exposureInfo) {

    public OrderContext(int currentTurn, Map<Long, Map<Long, Integer>> cooldownsByStack, Set<Long> reinforcingStackIds,
                        int sideGroupCount, OrderType hold, List<OrderType> randomPool,
                        Map<Long, Integer> enemyLevels, Set<Long> committedStackIds, Set<Long> reinforcedStackIds) {
        this(currentTurn, cooldownsByStack, reinforcingStackIds, sideGroupCount, hold, randomPool, enemyLevels,
                committedStackIds, reinforcedStackIds, Map.of());
    }

    public OrderContext(int currentTurn, Map<Long, Map<Long, Integer>> cooldownsByStack, Set<Long> reinforcingStackIds,
                        int sideGroupCount, OrderType hold, List<OrderType> randomPool,
                        Map<Long, Integer> enemyLevels) {
        this(currentTurn, cooldownsByStack, reinforcingStackIds, sideGroupCount, hold, randomPool, enemyLevels,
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

    public int enemyLevel(Long stackId) {
        return enemyLevels.getOrDefault(stackId, 0);
    }

    /** Lo que el enemigo sabe de un grupo propio (0-100); sin dato, el suelo de la información (furtivo). */
    public double exposureInfo(Long stackId) {
        return exposureInfo.getOrDefault(stackId, InfoFormulas.INFO_FLOOR);
    }
}
