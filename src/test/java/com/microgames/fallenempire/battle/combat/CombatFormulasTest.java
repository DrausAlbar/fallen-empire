package com.microgames.fallenempire.battle.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CombatFormulasTest {

    @Test
    void hitChanceMultipliesTheFactorsAndIsClamped() {
        assertEquals(0.9 * 0.5 * 0.8 * 0.5 * 1.0, CombatFormulas.hitChance(0.9, 0.5, 0.8, 0.5, 1.0), 1e-9);
        assertEquals(0.05, CombatFormulas.hitChance(0.01, 1, 1, 1, 1), 1e-9);
        assertEquals(0.95, CombatFormulas.hitChance(5.0, 1, 1, 1, 1), 1e-9);
    }

    @Test
    void penetrationLetsPartOfTheDamageThroughTheShield() {
        assertEquals(0.2 * 4 / 44, CombatFormulas.shieldBleed(4, 10, 1), 1e-9);    // autocañón contra caza: 1,8 %
        assertEquals(0.6, CombatFormulas.shieldBleed(25, 10, 1), 1e-9);            // cañón medio contra caza: 60 %
        assertEquals(0.2 * 25 / 65, CombatFormulas.shieldBleed(25, 40, 1), 1e-9);  // ...contra destructor: 7,7 %
        assertEquals(1 - 70.0 / 90, CombatFormulas.shieldBleed(90, 70, 1), 1e-9);  // torpedo contra acorazado: 22 %
        assertEquals(0.2 * 120 / 160, CombatFormulas.shieldBleed(120, 1000, 1), 1e-9);  // escudo durísimo: 15 %
        assertEquals(CombatFormulas.MAX_SHIELD_BLEED, CombatFormulas.shieldBleed(1000, 10, 1), 1e-9);   // el tope
        assertEquals(1.0, CombatFormulas.shieldBleed(4, 10, 0), 1e-9);     // sin escudo: todo pasa
    }

    @Test
    void aWornShieldIsLessHard() {
        // Destructor (dureza 40) contra cañón medio (25): lleno solo pasa el mínimo; a la mitad es como dureza 20
        assertEquals(0.2 * 25 / 65, CombatFormulas.shieldBleed(25, 40, 1.0), 1e-9);
        assertEquals(1 - 20.0 / 25, CombatFormulas.shieldBleed(25, 40, 0.5), 1e-9);
        assertEquals(CombatFormulas.MAX_SHIELD_BLEED, CombatFormulas.shieldBleed(25, 40, 0.1), 1e-9);   // casi agotado: el tope
    }

    // ---------- Fuego focalizado y disperso ----------

    @Test
    void aThirdOfTheShipsRoundedUpFireFocused() {
        assertEquals(4, CombatFormulas.focusShips(10));
        assertEquals(1, CombatFormulas.focusShips(3));
        assertEquals(1, CombatFormulas.focusShips(1));   // una nave sola concentra su fuego
        assertEquals(0, CombatFormulas.focusShips(0));
    }

    @Test
    void bigWeaponsAimBadlyAtSmallSignatures() {
        assertEquals(1.0, CombatFormulas.sizeFactor(100, 80), 1e-9);    // acorazado frente a cañón pesado
        assertEquals(0.125, CombatFormulas.sizeFactor(10, 80), 1e-9);   // caza frente a cañón pesado
        assertEquals(1.0, CombatFormulas.sizeFactor(10, 10), 1e-9);     // caza frente a autocañón
        assertEquals(1.0, CombatFormulas.sizeFactor(5, 0), 1e-9);       // sin resolución definida
    }

    @Test
    void evasionWeighsMoreUpClose() {
        // caza (evasión 40) en la misma zona: movimiento aparente 80
        assertEquals(60.0 / 140.0, CombatFormulas.trackingFactor(60, 40, 0), 1e-9);
        // a 3 zonas: 40 x 2 / 4 = 20
        assertEquals(60.0 / 80.0, CombatFormulas.trackingFactor(60, 40, 3), 1e-9);
        // un arma lenta apenas sigue a un caza cercano y sí a un acorazado lejano
        assertTrue(CombatFormulas.trackingFactor(5, 40, 0) < 0.1);
        assertTrue(CombatFormulas.trackingFactor(5, 5, 3) > 0.6);
        assertEquals(1.0, CombatFormulas.trackingFactor(0, 0, 0), 1e-9);
        assertEquals(0.0, CombatFormulas.trackingFactor(0, 10, 0), 1e-9);
    }

    @Test
    void infoFactorGoesFromTheMinimumAtTheFloorToTheMaximum() {
        assertEquals(CombatFormulas.MIN_INFO_ACCURACY, CombatFormulas.infoFactor(InfoFormulas.INFO_FLOOR), 1e-9);
        assertEquals(CombatFormulas.MIN_INFO_ACCURACY, CombatFormulas.infoFactor(0), 1e-9);
        assertEquals(CombatFormulas.MAX_INFO_ACCURACY, CombatFormulas.infoFactor(100), 1e-9);
        assertEquals(0.825, CombatFormulas.infoFactor(55), 1e-9);
    }

    @Test
    void missileDefenseGrowsWithTheLaunchDistance() {
        assertEquals(2.0 / 3.0, CombatFormulas.missileDefenseFactor(0), 1e-9);
        assertEquals(5.0 / 6.0, CombatFormulas.missileDefenseFactor(1), 1e-9);
        assertEquals(1.0, CombatFormulas.missileDefenseFactor(2), 1e-9);
        assertEquals(1.0, CombatFormulas.missileDefenseFactor(4), 1e-9);
        // el antiaéreo de un destructor: 60 % desde su misma zona, 90 % desde 2 zonas
        assertEquals(0.6, CombatFormulas.INTERCEPT_MAX_CHANCE * CombatFormulas.missileDefenseFactor(0), 1e-9);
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
        assertEquals(1, CombatFormulas.effectiveDistance(3, 4, 0, 0));
        assertEquals(2, CombatFormulas.effectiveDistance(7, 8, 0, 1));   // hacia la Reserva
        assertEquals(2, CombatFormulas.effectiveDistance(8, 7, 1, 0));   // desde la Reserva, igual
        assertEquals(0, CombatFormulas.effectiveDistance(4, 4, 0, 0));
        assertEquals(0, CombatFormulas.effectiveDistance(8, 8, 1, 1));   // dentro de la Reserva: corta distancia
    }
}
