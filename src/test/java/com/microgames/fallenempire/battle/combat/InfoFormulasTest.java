package com.microgames.fallenempire.battle.combat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.ShipSize;

class InfoFormulasTest {

    @Test
    void detectabilityCompressesTheSignature() {
        assertEquals(1.0, InfoFormulas.detectability(100), 1e-9);
        assertEquals(Math.pow(0.1, 0.15), InfoFormulas.detectability(10), 1e-9);   // caza ligero: ~0,71
        assertEquals(0, InfoFormulas.detectability(0), 1e-9);
    }

    @Test
    void theCapDependsOnSensorsTypeDetectabilityAndDistance() {
        // crucero (85, largo alcance 0,85) contra un acorazado (firma 100) a 4 zonas: 85 x 0,85^4
        assertEquals(85 * Math.pow(0.85, 4), InfoFormulas.passiveCap(85, 0.85, 100, 1, 4), 1e-9);
        // la firma efectiva reducida (en tránsito, x0,5) baja el tope en proporción
        assertEquals(85 * Math.pow(0.85, 4) * 0.5, InfoFormulas.passiveCap(85, 0.85, 100, 0.5, 4), 1e-9);
        // los sensores de proximidad no ven nada de lejos, pero lo ven todo de cerca
        assertEquals(InfoFormulas.INFO_FLOOR, InfoFormulas.passiveCap(200, 0.5, 10, 1, 5), 1e-9);
        assertEquals(InfoFormulas.INFO_MAX, InfoFormulas.passiveCap(200, 0.5, 10, 1, 0), 1e-9);
        assertEquals(InfoFormulas.INFO_FLOOR, InfoFormulas.passiveCap(0, 0.85, 100, 1, 0), 1e-9);
    }

    @Test
    void aCruiserFixesTheLineFromTheLineButCannotIdentifyMediumOrSmallTargetsUpClose() {
        double small = InfoFormulas.detectability(10);
        double medium = InfoFormulas.detectability(50);
        assertTrue(85 * small * Math.pow(0.85, 4) >= InfoFormulas.POSITION_INFO);      // a 4 zonas, posición fijada
        assertTrue(85 * medium * Math.pow(0.85, 2) < InfoFormulas.IDENTIFIED_INFO);    // a 2 zonas, sin identificar
        assertTrue(85 * small * Math.pow(0.85, 2) < InfoFormulas.IDENTIFIED_INFO);
    }

    @Test
    void theInformationApproachesItsCapGradually() {
        // empieza en el suelo y recorre el 20 % de la diferencia cada turno
        assertEquals(10 + 0.2 * 40, InfoFormulas.nextInfo(InfoFormulas.INFO_FLOOR, 50, 0), 1e-9);
        double info = InfoFormulas.INFO_FLOOR;
        for (int i = 0; i < 80; i++) {
            info = InfoFormulas.nextInfo(info, 50, 0);
        }
        assertEquals(50.0, info, 1e-5);
        // por encima del tope decae hacia él
        assertEquals(100 - 0.2 * 50, InfoFormulas.nextInfo(100, 50, 0), 1e-9);
        assertEquals(100 - 0.2 * 90, InfoFormulas.nextInfo(100, InfoFormulas.INFO_FLOOR, 0), 1e-9);
    }

    @Test
    void twoReconTurnsRevealTheirZoneFromTheFloor() {
        // el reconocimiento sube el tope a 100 y suma 40 por turno
        double info = InfoFormulas.nextInfo(InfoFormulas.INFO_FLOOR, 100, 40);   // 10 + 18 + 40 = 68
        assertEquals(68.0, info, 1e-9);
        info = InfoFormulas.nextInfo(info, 100, 40);
        assertEquals(InfoFormulas.INFO_MAX, info, 1e-9);
    }

    @Test
    void reconOnTheNextZoneScalesWithDetectability() {
        assertEquals(25.0, InfoFormulas.reconNextZoneGain(25, 100), 1e-9);
        assertEquals(25 * Math.pow(0.1, 0.15), InfoFormulas.reconNextZoneGain(25, 10), 1e-9);
    }

    @Test
    void retreatingLosesInformationBySizeAndAdvancingKeepsIt() {
        assertEquals(40.0, InfoFormulas.afterRetreat(100, ShipSize.SMALL, 1), 1e-9);
        assertEquals(70.0, InfoFormulas.afterRetreat(100, ShipSize.MEDIUM, 1), 1e-9);
        assertEquals(90.0, InfoFormulas.afterRetreat(100, ShipSize.LARGE, 1), 1e-9);
        assertEquals(16.0, InfoFormulas.afterRetreat(100, ShipSize.SMALL, 2), 1e-9);
        assertEquals(InfoFormulas.INFO_FLOOR, InfoFormulas.afterRetreat(20, ShipSize.SMALL, 3), 1e-9);
        assertEquals(100.0, InfoFormulas.afterRetreat(100, ShipSize.SMALL, -1), 1e-9);   // avanzar no resta
    }

    @Test
    void levelsFollowTheThresholds() {
        assertEquals(0, InfoFormulas.level(InfoFormulas.INFO_FLOOR));
        assertEquals(0, InfoFormulas.level(29.9));
        assertEquals(1, InfoFormulas.level(30));
        assertEquals(1, InfoFormulas.level(59.9));
        assertEquals(2, InfoFormulas.level(60));
    }

    @Test
    void theShipCountRangeNarrowsWithInformation() {
        assertNull(InfoFormulas.countRange(20, 29, 0.5));                            // solo contacto
        assertNull(InfoFormulas.countRange(20, 59, 0.5));                            // posición fijada: solo la clase
        assertArrayEquals(new int[] { 16, 24 }, InfoFormulas.countRange(20, 60, 0.5));  // identificado: ±20 %
        assertArrayEquals(new int[] { 20, 28 }, InfoFormulas.countRange(20, 60, 0.0));  // todo por encima
        assertArrayEquals(new int[] { 12, 20 }, InfoFormulas.countRange(20, 60, 1.0));  // todo por debajo
        assertArrayEquals(new int[] { 20, 20 }, InfoFormulas.countRange(20, 75, 0.3));  // estado: exacto
    }

    @Test
    void theShipCountRangeAlwaysContainsTheRealValue() {
        for (int ships = 1; ships <= 60; ships += 7) {
            for (double info = 60; info <= 100; info += 4.5) {
                for (double offset = 0; offset < 1; offset += 0.13) {
                    int[] r = InfoFormulas.countRange(ships, info, offset);
                    assertTrue(r[0] >= 1 && r[0] <= ships && r[1] >= ships,
                            ships + " naves, info " + info + ", offset " + offset);
                }
            }
        }
    }

    @Test
    void theOffsetIsStableForTheSameBattleObserverAndGroup() {
        double a = InfoFormulas.stableOffset(1234L, 1L, 20L);
        assertEquals(a, InfoFormulas.stableOffset(1234L, 1L, 20L), 0);
        assertTrue(a >= 0 && a < 1);
    }
}
