package com.microgames.fallenempire.battle.combat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.ShipSize;

class InfoFormulasTest {

    @Test
    void passiveGainDependsOnSensorsSignatureAndDistance() {
        // sensores 50 contra firma 100 a 2 zonas: 50 x 1 x 5 x 0,25
        assertEquals(62.5, InfoFormulas.passiveGain(50, 100, 2), 1e-9);
        // el mismo observador contra un caza (firma 10): diez veces menos
        assertEquals(6.25, InfoFormulas.passiveGain(50, 10, 2), 1e-9);
        // cada zona de distancia la reduce a la mitad
        assertEquals(12.5, InfoFormulas.passiveGain(50, 10, 1), 1e-9);
        assertEquals(0, InfoFormulas.passiveGain(0, 10, 0), 1e-9);
    }

    @Test
    void theFirstCalculationStartsAtThePassiveRestLevel() {
        assertEquals(40.0, InfoFormulas.initialInfo(6, 0), 1e-9);              // 6 / 0,15
        assertEquals(InfoFormulas.INFO_FLOOR, InfoFormulas.initialInfo(0, 0), 1e-9);
        assertEquals(InfoFormulas.INFO_MAX, InfoFormulas.initialInfo(50, 0), 1e-9);
        assertEquals(95.0, InfoFormulas.initialInfo(6, 55), 1e-9);             // + reconocimiento de este turno
    }

    @Test
    void withoutSourcesTheInformationDecaysToTheFloor() {
        assertEquals(85.0, InfoFormulas.nextInfo(100, 0), 1e-9);
        double info = 100;
        for (int i = 0; i < 30; i++) {
            info = InfoFormulas.nextInfo(info, 0);
        }
        assertEquals(InfoFormulas.INFO_FLOOR, info, 1e-9);
    }

    @Test
    void twoReconTurnsRevealAFighterFromTheFloor() {
        double info = InfoFormulas.INFO_FLOOR;
        info = InfoFormulas.nextInfo(info, 55);    // 10 x 0,85 + 55 = 63,5
        assertEquals(63.5, info, 1e-9);
        info = InfoFormulas.nextInfo(info, 55);
        assertTrue(info >= InfoFormulas.FULL_INFO);
    }

    @Test
    void reconOnTheNextZoneSeesBigGroupsBetterThanFighters() {
        assertEquals(25 * 100.0 / 120, InfoFormulas.reconNextZoneGain(25, 100), 1e-9);
        assertEquals(25 * 10.0 / 30, InfoFormulas.reconNextZoneGain(25, 10), 1e-9);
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
        assertArrayEquals(new int[] { 10, 30 }, InfoFormulas.countRange(20, 30, 0.5));  // ±50 %
        assertArrayEquals(new int[] { 20, 24 }, InfoFormulas.countRange(20, 60, 0.0));  // ±10 %, todo por encima
        assertArrayEquals(new int[] { 16, 20 }, InfoFormulas.countRange(20, 60, 1.0));  // todo por debajo
        assertArrayEquals(new int[] { 20, 20 }, InfoFormulas.countRange(20, 75, 0.3));  // exacto
    }

    @Test
    void theShipCountRangeAlwaysContainsTheRealValue() {
        for (int ships = 1; ships <= 60; ships += 7) {
            for (double info = 30; info <= 100; info += 4.5) {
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
