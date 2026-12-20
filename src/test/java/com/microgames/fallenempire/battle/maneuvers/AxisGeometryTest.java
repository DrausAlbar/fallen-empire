package com.microgames.fallenempire.battle.maneuvers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.rules.BattleRules;

/** El eje de 3000 unidades: anchos, centros, zona de cada punto y viajes al centro del destino. */
class AxisGeometryTest {

    private final ZoneGeometry g = ZoneGeometry.STANDARD;

    @Test
    void theWidthsAddUpToTheAxis() {
        int total = 0;
        for (int w : BattleRules.ZONE_WIDTHS) {
            total += w;
        }
        assertEquals(BattleRules.AXIS_LENGTH, total);
        assertEquals(BattleRules.LAST_ZONE + 1, g.zoneCount());
    }

    @Test
    void centersAndBordersOfTheZones() {
        assertEquals(125, g.center(0));      // reserva: 0-250
        assertEquals(450, g.center(1));      // retaguardia: 250-650
        assertEquals(1500, g.center(4));     // tierra de nadie: 1250-1750
        assertEquals(2550, g.center(7));     // retaguardia enemiga: 2350-2750
        assertEquals(0, g.zoneOf(0));
        assertEquals(0, g.zoneOf(249));
        assertEquals(1, g.zoneOf(250));      // la frontera es de la zona siguiente
        assertEquals(4, g.zoneOf(1250));
        assertEquals(8, g.zoneOf(3000));
    }

    @Test
    void travelGoesToTheCenterOfTheDestinationFromAnyPoint() {
        // retaguardia (450) a línea (800): 350 u a 50 por tick -> 7 ticks
        assertEquals(7, g.travelTurns(1, 2, 50));
        // desde un punto cualquiera
        assertEquals(2, g.travelTurnsFrom(700, 2, 50));
        assertEquals(0, g.travelTurnsFrom(800, 2, 50));
        // posición a mitad de camino, en línea recta
        assertEquals(625, g.positionAt(450, 2, 1, 2));
        assertEquals(800, g.positionAt(450, 2, 2, 2));
    }
}
