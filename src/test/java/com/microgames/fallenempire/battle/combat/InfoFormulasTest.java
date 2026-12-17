package com.microgames.fallenempire.battle.combat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.ShipSize;

class InfoFormulasTest {

    @Test
    void theWaveSeesSignaturesFromItsValueUp() {
        assertEquals(1.0, InfoFormulas.waveFactor(40, 40), 1e-9);          // firma igual a la onda
        assertEquals(1.0, InfoFormulas.waveFactor(40, 100), 1e-9);         // como mucho 1
        assertEquals(0.8, InfoFormulas.waveFactor(40, 20), 1e-9);          // la mitad
        assertEquals(0.5, InfoFormulas.waveFactor(40, 8), 1e-9);           // un caza ligero ante onda larga
        assertEquals(1.0, InfoFormulas.waveFactor(8, 8), 1e-9);            // la onda corta lo ve
        assertEquals(0, InfoFormulas.waveFactor(40, 0), 1e-9);
    }

    @Test
    void theGainDependsOnPowerWaveRangeAndCloseness() {
        // crucero (potencia 85, onda larga, alcance 0,8) contra un acorazado a 4 zonas: 0,2 x 85 x 0,8^4
        assertEquals(0.2 * 85 * Math.pow(0.8, 4), InfoFormulas.passiveGain(85, 0.8, 40, 100, 4), 1e-9);
        // en la misma zona gana 7/3 veces más deprisa y a 1 zona, 1,47
        assertEquals(0.2 * 85 * 7.0 / 3.0, InfoFormulas.passiveGain(85, 0.8, 40, 100, 0), 1e-9);
        assertEquals(0.2 * 85 * 0.8 * 1.47, InfoFormulas.passiveGain(85, 0.8, 40, 100, 1), 1e-9);
        assertEquals(0, InfoFormulas.passiveGain(0, 0.8, 40, 100, 0), 1e-9);
    }

    @Test
    void theInformationSettlesWhereGainMeetsLoss() {
        // relación ganancia / pérdida de cada nivel
        assertEquals(30, InfoFormulas.equilibrium(100 * 0.2 * 0.3 / 0.91, 0.2), 1e-6);
        assertEquals(60, InfoFormulas.equilibrium(100 * 0.2 * 0.6 / 0.64, 0.2), 1e-6);
        assertEquals(90, InfoFormulas.equilibrium(100 * 0.2 * 0.9 / 0.19, 0.2), 1e-6);
        assertTrue(InfoFormulas.equilibrium(1e6, 0.2) < 100.0);              // nunca llega a 100
        assertEquals(InfoFormulas.INFO_FLOOR, InfoFormulas.equilibrium(0, 0.2), 1e-9);
    }

    @Test
    void theInformationApproachesItsEquilibriumGradually() {
        double gain = 100 * 0.2 * 0.6 / 0.64;   // equilibrio 60
        double first = InfoFormulas.nextInfo(InfoFormulas.INFO_FLOOR, gain, 0.2);
        assertTrue(first > InfoFormulas.INFO_FLOOR && first < 60);
        double info = InfoFormulas.INFO_FLOOR;
        for (int i = 0; i < 40; i++) {
            info = InfoFormulas.nextInfo(info, gain, 0.2);
        }
        assertEquals(60.0, info, 1e-6);
        // sin ganancia baja el 20 % del camino hasta el suelo: 100 - 0,2 × 90
        assertEquals(82.0, InfoFormulas.nextInfo(100, 0, 0.2), 1e-9);
        // con más potencia se llega antes: la velocidad es pérdida + ganancia / 100
        assertTrue(InfoFormulas.nextInfo(10, 4 * gain, 0.2) - 10 > first - 10);
    }

    @Test
    void aCruiserFixesTheLineFromTheLineButCannotIdentifyMediumOrSmallTargetsAtTwoZones() {
        double loss = InfoFormulas.INFO_LOSS_RATE;
        // a 4 zonas: posición fijada de un crucero, no de un destructor
        assertTrue(InfoFormulas.equilibrium(InfoFormulas.passiveGain(85, 0.8, 40, 40, 4), loss)
                >= InfoFormulas.POSITION_INFO);
        assertTrue(InfoFormulas.equilibrium(InfoFormulas.passiveGain(85, 0.8, 40, 25, 4), loss)
                < InfoFormulas.POSITION_INFO);
        // a 2 zonas no identifica destructores ni cazas
        assertTrue(InfoFormulas.equilibrium(InfoFormulas.passiveGain(85, 0.8, 40, 25, 2), loss)
                < InfoFormulas.IDENTIFIED_INFO);
        assertTrue(InfoFormulas.equilibrium(InfoFormulas.passiveGain(85, 0.8, 40, 8, 2), loss)
                < InfoFormulas.IDENTIFIED_INFO);
    }

    @Test
    void fightersSeeEverythingInTheirZoneAndLittleFarAway() {
        double loss = InfoFormulas.INFO_LOSS_RATE;
        assertTrue(InfoFormulas.equilibrium(InfoFormulas.passiveGain(200, 0.35, 8, 8, 0), loss)
                > 85);
        assertTrue(InfoFormulas.equilibrium(InfoFormulas.passiveGain(200, 0.35, 8, 100, 2), loss)
                < InfoFormulas.POSITION_INFO);
    }

    @Test
    void reconOnTheNextZoneScalesWithTheWave() {
        assertEquals(25.0, InfoFormulas.reconNextZoneGain(25, 8, 100), 1e-9);
        assertEquals(25 * 0.5, InfoFormulas.reconNextZoneGain(25, 40, 8), 1e-9);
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
        assertArrayEquals(new int[] { 16, 24 }, InfoFormulas.countRange(20, 30, 0.5));  // posición fijada: ±20 %
        assertArrayEquals(new int[] { 20, 28 }, InfoFormulas.countRange(20, 30, 0.0));  // todo por encima
        assertArrayEquals(new int[] { 12, 20 }, InfoFormulas.countRange(20, 30, 1.0));  // todo por debajo
        assertArrayEquals(new int[] { 18, 22 }, InfoFormulas.countRange(20, 60, 0.5));  // identificado: más estrecho
        assertArrayEquals(new int[] { 20, 20 }, InfoFormulas.countRange(20, 75, 0.3));  // estado: exacto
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

    @Test
    void moreShipsObserveAlittleFasterAndTheCommandNetworkDoesNotDependOnThem() {
        assertEquals(1.0, InfoFormulas.observerShipsFactor(5, false), 1e-9);
        assertEquals(0.575, InfoFormulas.observerShipsFactor(1, false), 0.001);
        assertEquals(1.152, InfoFormulas.observerShipsFactor(40, false), 0.001);
        assertEquals(1.0, InfoFormulas.observerShipsFactor(1, true), 1e-9);
    }

    @Test
    void theBestObserverCountsWholeAndTheOthersAddLess() {
        assertEquals(10.0, InfoFormulas.combinedGain(java.util.List.of(10.0)), 1e-9);
        // 10 + 15 % de 8 + 7,5 % de 4
        assertEquals(10 + 1.2 + 0.3, InfoFormulas.combinedGain(java.util.List.of(4.0, 10.0, 8.0)), 1e-9);
        assertEquals(0.0, InfoFormulas.combinedGain(java.util.List.of()), 1e-9);
    }
}
