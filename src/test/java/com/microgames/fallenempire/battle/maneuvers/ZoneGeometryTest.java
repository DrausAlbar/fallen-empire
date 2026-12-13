package com.microgames.fallenempire.battle.maneuvers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ZoneGeometryTest {

    // Distancias del seeder: 0, 100, 100, 150, 200, 200, 150, 100, 100
    private final ZoneGeometry geometry = ZoneGeometry.of(0, 100, 100, 150, 200, 200, 150, 100, 100);

    @Test
    void distanceAddsTheTravelUnitsBetweenZones() {
        assertEquals(150, geometry.distance(2, 3));
        assertEquals(350, geometry.distance(2, 4));
        assertEquals(350, geometry.distance(4, 2));
    }

    @Test
    void travelTurnsRoundUpWithAMinimumOfOne() {
        assertEquals(0, geometry.travelTurns(3, 3, 150));
        assertEquals(1, geometry.travelTurns(2, 3, 150));     // caza ligero, una zona
        assertEquals(3, geometry.travelTurns(2, 4, 150));     // 350 / 150 = 2,33 -> 3
        assertEquals(4, geometry.travelTurns(2, 3, 40));      // acorazado: 150 / 40 = 3,75 -> 4
        assertEquals(1, geometry.travelTurns(0, 1, 1000));    // nunca menos de 1 turno
    }

    @Test
    void zeroSpeedIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> geometry.travelTurns(0, 1, 0));
    }
}
