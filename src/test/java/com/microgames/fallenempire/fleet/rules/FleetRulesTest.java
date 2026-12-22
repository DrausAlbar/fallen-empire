package com.microgames.fallenempire.fleet.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Reglas puras de las flotas: caminos, tiempos de viaje y dividir. */
class FleetRulesTest {

    private final Map<Long, List<Routes.Edge>> graph = Routes.graph(List.of(
            new Routes.Lane(1, 2, 300), new Routes.Lane(2, 3, 300), new Routes.Lane(1, 3, 900),
            new Routes.Lane(3, 4, 100), new Routes.Lane(8, 9, 100)));

    @Test
    void theShortestPathFollowsTheLanesAndSkipsTheStart() {
        assertEquals(List.of(2L, 3L, 4L), Routes.shortestPath(graph, 1, 4));
        assertEquals(List.of(2L), Routes.shortestPath(graph, 1, 2));
        assertEquals(List.of(), Routes.shortestPath(graph, 1, 1));
        assertEquals(List.of(), Routes.shortestPath(graph, 1, 9), "sin camino");
        assertEquals(List.of(), Routes.shortestPath(graph, 1, 77), "sistema sin rutas");
        assertEquals(300, Routes.length(graph, 2, 1));
        assertEquals(-1, Routes.length(graph, 1, 4));
    }

    @Test
    void theSlowestShipSetsTheTravelTime() {
        assertEquals(55, TravelRules.fleetSpeed(List.of(158, 55, 77)));
        assertEquals(0, TravelRules.fleetSpeed(List.of()));
        assertEquals(7200, TravelRules.legSeconds(600, 55));
        assertEquals(TravelRules.MIN_LEG_SECONDS, TravelRules.legSeconds(1, 158));
        assertEquals(0.5, TravelRules.progress(100, 300, 200));
        assertEquals(1.0, TravelRules.progress(100, 300, 999));
    }

    @Test
    void aSplitLeavesAtLeastOneShip() {
        Map<String, Integer> have = Map.of("A", 2, "B", 1);
        assertNull(FleetSplit.problem(have, Map.of("A", 2)));
        assertEquals("En la flota tiene que quedar al menos una nave.",
                FleetSplit.problem(have, Map.of("A", 2, "B", 1)));
        assertEquals("La flota no tiene tantas naves de esa clase.", FleetSplit.problem(have, Map.of("B", 2)));
        assertEquals("Elige qué naves separar.", FleetSplit.problem(have, Map.of("A", 0)));
        assertEquals("Las cantidades no pueden ser negativas.", FleetSplit.problem(have, Map.of("A", -1)));
    }
}
