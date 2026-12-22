package com.microgames.fallenempire.colony.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

class StartSectorsTest {

    private static final List<Long> STARTS = List.of(10L, 20L, 30L);

    @Test
    void onlyAFreeStartSectorCanBeChosen() {
        assertNull(StartSectors.problem(20, STARTS, Set.of(10L)));
        assertEquals("Ese sector no es inicial.", StartSectors.problem(15, STARTS, Set.of()));
        assertEquals("Ese sector ya lo ha elegido otro jugador.", StartSectors.problem(10, STARTS, Set.of(10L)));
    }

    @Test
    void playersWithoutSectorGetTheFreeOnesInOrder() {
        assertEquals(Map.of(7L, 10L, 8L, 30L), StartSectors.assign(List.of(7L, 8L), STARTS, Set.of(20L)));
        assertEquals(List.of(7L, 8L), List.copyOf(StartSectors.assign(List.of(7L, 8L), STARTS, Set.of()).keySet()));
    }

    @Test
    void withoutFreeSectorsTheLastOnesGetNone() {
        assertEquals(Map.of(7L, 30L), StartSectors.assign(List.of(7L, 8L), STARTS, Set.of(10L, 20L)));
    }
}