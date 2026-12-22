package com.microgames.fallenempire.warfare.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.fleet.rules.FleetStance;
import com.microgames.fallenempire.fleet.rules.Routes;

/** Retiradas del combate automático según la postura, y adónde va la flota. */
class RetreatRulesTest {

    @Test
    void avoidLeavesBeforeTheRoundOnlyWhenOutmatched() {
        assertTrue(RetreatRules.beforeRound(FleetStance.AVOID, 100, 150));
        assertFalse(RetreatRules.beforeRound(FleetStance.AVOID, 200, 150));
        assertFalse(RetreatRules.beforeRound(FleetStance.TO_THE_DEATH, 1, 1000));
        assertFalse(RetreatRules.beforeRound(FleetStance.PRUDENT, 1, 1000), "las demás esperan a la ronda");
    }

    @Test
    void eachStanceHasItsOwnThresholdAfterTheRound() {
        assertTrue(RetreatRules.afterRound(FleetStance.PRUDENT, 1000, 700, 700, 100), "30 % perdido");
        assertFalse(RetreatRules.afterRound(FleetStance.PRUDENT, 1000, 701, 701, 100000));
        assertTrue(RetreatRules.afterRound(FleetStance.RETREAT, 1000, 1000, 1000, 1500));
        assertFalse(RetreatRules.afterRound(FleetStance.RETREAT, 1000, 1000, 1000, 1499));
        assertFalse(RetreatRules.afterRound(FleetStance.TO_THE_DEATH, 1000, 1, 1, 100000));
        assertFalse(RetreatRules.afterRound(FleetStance.RETREAT, 1000, 1000, 1, 0), "sin nada armado enfrente, no");
    }

    @Test
    void retreatsTowardsTheNearestOwnSystemOrTheNearestNeighbour() {
        Map<Long, List<Routes.Edge>> graph = Routes.graph(List.of(new Routes.Lane(1, 2, 10), new Routes.Lane(1, 3, 5),
                new Routes.Lane(2, 4, 10), new Routes.Lane(3, 5, 50)));
        assertEquals(OptionalLong.of(2), RetreatRules.destination(graph, 1, Set.of(4L, 5L)), "4 está a 20, 5 a 55");
        assertEquals(OptionalLong.of(3), RetreatRules.destination(graph, 1, Set.of()), "el vecino más cercano");
        assertEquals(OptionalLong.of(3), RetreatRules.destination(graph, 1, Set.of(1L)), "su propio sistema no cuenta");
        assertTrue(RetreatRules.destination(graph, 9, Set.of(4L)).isEmpty());
    }
}
