package com.microgames.fallenempire.battle.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CombatFormulasTest {

    @Test
    void visibilityDependsOnSensorsAgainstSignature() {
        assertEquals(2, CombatFormulas.visibilityLevel(100, 50));   // sobra
        assertEquals(2, CombatFormulas.visibilityLevel(50, 50));    // justo
        assertEquals(1, CombatFormulas.visibilityLevel(30, 50));    // solo posición
        assertEquals(0, CombatFormulas.visibilityLevel(20, 50));    // oculto
        assertEquals(2, CombatFormulas.visibilityLevel(0, 0));      // firma nula: siempre visible
    }

    @Test
    void trackingReducesTheEffectOfEvasion() {
        // firma 10, evasión 40: con seguimiento 0,3 la esquiva efectiva es 40 x (1 - 0,3) = 28 -> 10/38
        assertEquals(10.0 / 38.0, CombatFormulas.hitChance(1.0, 10, 40, 0.3, 0), 1e-9);
        // más seguimiento, menos peso de la evasión: con 0,7 la esquiva efectiva es 12 -> 10/22
        assertEquals(10.0 / 22.0, CombatFormulas.hitChance(1.0, 10, 40, 0.7, 0), 1e-9);
        // con seguimiento perfecto la evasión no cuenta
        assertEquals(0.95, CombatFormulas.hitChance(1.0, 10, 40, 1.0, 0), 1e-9);
    }

    @Test
    void intelligenceRaisesAccuracyAndHitChanceIsClamped() {
        double without = CombatFormulas.hitChance(1.0, 10, 40, 0.3, 0);
        double with = CombatFormulas.hitChance(1.0, 10, 40, 0.3, 1.0);
        assertEquals(without * 1.25, with, 1e-9);
        assertEquals(0.05, CombatFormulas.hitChance(0.01, 10, 40, 0.0, 0), 1e-9);
        assertEquals(0.95, CombatFormulas.hitChance(5.0, 100, 0, 1.0, 1.0), 1e-9);
    }

    @Test
    void armorFactorHasAFloorAndACeiling() {
        assertEquals(1.0, CombatFormulas.armorFactor(80, 20), 1e-9);     // penetra de sobra
        assertEquals(0.5, CombatFormulas.armorFactor(10, 20), 1e-9);
        assertEquals(0.1, CombatFormulas.armorFactor(1, 80), 1e-9);      // el suelo
        assertEquals(1.0, CombatFormulas.armorFactor(5, 0), 1e-9);       // sin blindaje
    }

    @Test
    void varianceIsCenteredOnOne() {
        assertEquals(1.0, CombatFormulas.variance(0.5), 1e-9);
        assertEquals(0.9, CombatFormulas.variance(0.0), 1e-9);
        assertEquals(1.1, CombatFormulas.variance(1.0), 1e-9);
    }

    @Test
    void reservesAddOneToTheEffectiveDistance() {
        assertEquals(1, CombatFormulas.effectiveDistance(3, 4, 0));
        assertEquals(2, CombatFormulas.effectiveDistance(7, 8, 1));
        assertEquals(0, CombatFormulas.effectiveDistance(4, 4, 0));
    }
}
