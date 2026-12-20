package com.microgames.fallenempire.battle.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CombatFormulasTest {

    @Test
    void aShieldTakesEightyPercentReducedByItsHardnessAndTwentyPercentGoesToTheHull() {
        // 100 de daño, penetración 50 contra dureza 100 (escudo lleno): al escudo 80 × 0,5 = 40; al casco 20 × blindaje
        CombatFormulas.Impact hit = CombatFormulas.impact(100, 50, 100, 1000, 1000, 0.6, 1000);
        assertEquals(40, hit.shield(), 1e-9);
        assertEquals(12, hit.hull(), 1e-9);
        assertEquals(12, hit.penetrated(), 1e-9);
        // la penetración supera la dureza: el 80 % entero al escudo
        assertEquals(80, CombatFormulas.impact(100, 200, 100, 1000, 1000, 1.0, 1000).shield(), 1e-9);
    }

    @Test
    void whatTheShieldCannotCoverGoesToTheHullAndWithoutShieldEverythingDoes() {
        // quedan 10 de escudo (casi agotado, sin dureza): absorbe 10 de los 80; los 70 que no cubre pasan al casco
        CombatFormulas.Impact hit = CombatFormulas.impact(100, 50, 100, 10, 1000, 1.0, 1000);
        assertEquals(10, hit.shield(), 1e-9);
        assertEquals(20 + 70, hit.hull(), 1e-9);
        assertEquals(20, hit.penetrated(), 1e-9);
        assertEquals(60, CombatFormulas.impact(100, 50, 100, 0, 1000, 0.6, 1000).hull(), 1e-9);   // sin escudo
        assertEquals(5, CombatFormulas.impact(100, 50, 100, 0, 1000, 1.0, 5).hull(), 1e-9);       // no pasa del casco
    }

    @Test
    void aWornShieldIsLessHard() {
        assertEquals(0.5, CombatFormulas.shieldHardnessFactor(25, 50, 1.0), 1e-9);
        assertEquals(1.0, CombatFormulas.shieldHardnessFactor(25, 50, 0.5), 1e-9);   // a la mitad, dureza 25
        assertEquals(1.0, CombatFormulas.shieldHardnessFactor(25, 0, 1.0), 1e-9);    // sin dureza
    }

    @Test
    void intelAimsOnAStraightLineFromPositioningToComplete() {
        assertEquals(0.6, CombatFormulas.intelAccuracyFactor(20), 1e-9);     // por debajo de Posicionando, el mínimo
        assertEquals(0.6, CombatFormulas.intelAccuracyFactor(40), 1e-9);     // Posicionando
        assertEquals(0.6 + 0.5 * 20 / 55, CombatFormulas.intelAccuracyFactor(60), 1e-9);   // sin saltos
        assertEquals(1.1, CombatFormulas.intelAccuracyFactor(95), 1e-9);     // Completado
        assertEquals(1.1, CombatFormulas.intelAccuracyFactor(100), 1e-9);
    }

    @Test
    void aPriorityClassOnlyCountsOnceKnownAndAHardTargetIsNotTheFocus() {
        assertEquals(1.0, TrackingFormulas.classPriority(1.5, 79), 1e-9, "sin saber su clase, vale como las demás");
        assertEquals(1.5, TrackingFormulas.classPriority(1.5, 80), 1e-9);
        assertEquals(1.0, TrackingFormulas.classPriority(0, 95), 1e-9, "sin valor, 1");
        assertEquals(TrackingFormulas.LOW_HIT_FOCUS_WEIGHT, TrackingFormulas.focusWeight(0.1), 1e-9);
        assertEquals(1.0, TrackingFormulas.focusWeight(0.15), 1e-9);
    }

    // ---------- Fuego focalizado y disperso ----------

    @Test
    void aFifthOfTheShipsRoundedDownFireFocused() {
        assertEquals(2, CombatFormulas.focusShips(10));
        assertEquals(1, CombatFormulas.focusShips(5));
        assertEquals(1, CombatFormulas.focusShips(9));
        assertEquals(0, CombatFormulas.focusShips(4), "menos de 5 naves: todo es fuego disperso");
        assertEquals(0, CombatFormulas.focusShips(0));
        assertEquals(4, CombatFormulas.focusShips(10, 2.0));  // Disparos concentrados: el 40 %
        assertEquals(4, CombatFormulas.focusShips(4, 5.0));   // como mucho todas
    }

    @Test
    void theSizeAgainstTheResolutionGivesThreeQuartersWhenEqualAndOnlySubtracts() {
        assertEquals(0.75, CombatFormulas.sizeFactor(40, 40), 1e-9);
        assertEquals(1 / (1 + 4.0 / 3), CombatFormulas.sizeFactor(20, 40), 1e-9);  // la mitad: 43 %
        assertEquals(1 / (1 + 1.0 / 12), CombatFormulas.sizeFactor(80, 40), 1e-9); // el doble: 92 %
        assertTrue(CombatFormulas.sizeFactor(6, 40) < 0.07);                       // un caza ligero, casi nunca
        assertEquals(1.0, CombatFormulas.sizeFactor(5, 0), 1e-9);                  // sin resolución definida
    }

    @Test
    void theGroupSignatureGivesABonusOrAPenaltyAgainstTheWeaponMinimum() {
        assertEquals(1.0, CombatFormulas.signatureBonus(120, 120), 1e-9);
        assertEquals(Math.sqrt(2), CombatFormulas.signatureBonus(240, 120), 1e-9);    // el doble: ×1,41
        assertEquals(Math.sqrt(0.5), CombatFormulas.signatureBonus(60, 120), 1e-9);   // la mitad: ×0,71
        assertEquals(CombatFormulas.SIGNATURE_BONUS_MAX, CombatFormulas.signatureBonus(10_000, 120), 1e-9);
        assertEquals(CombatFormulas.SIGNATURE_BONUS_MIN, CombatFormulas.signatureBonus(1, 120), 1e-9);
        assertEquals(1.0, CombatFormulas.signatureBonus(50, 0), 1e-9);               // sin firma mínima
    }

    @Test
    void theMiddleDistanceIsTheMostDangerousWhateverTheTarget() {
        // proyectil 16, seguimiento 1: distancia ideal √16 - 1 = 3 pasos, contra cualquier evasión
        assertEquals(3.0, CombatFormulas.idealDistance(16, 1), 1e-9);
        assertEquals(0.0, CombatFormulas.idealDistance(5, 5), 1e-9);    // pegado
        for (double e : new double[] { 0.4, 2.0 }) {
            double ideal = CombatFormulas.dodgeFactor(e, 3, 16, 1);
            assertTrue(ideal > CombatFormulas.dodgeFactor(e, 1, 16, 1));
            assertTrue(ideal > CombatFormulas.dodgeFactor(e, 6, 16, 1));
        }
        // evasión 0,4 a 1 paso: vuelo 0,4×2/16 = 0,05; seguimiento 0,4/(2×1) = 0,2
        assertEquals(1 / (1 + 0.0025) / (1 + 0.04), CombatFormulas.dodgeFactor(0.4, 1, 16, 1), 1e-9);
        assertEquals(1.0, CombatFormulas.dodgeFactor(0, 2, 16, 1), 1e-9);   // un blanco quieto no esquiva
        assertEquals(0.0, CombatFormulas.dodgeFactor(1, 0, 0, 1), 1e-9);    // sin perfil no acierta a un blanco ágil
        assertEquals(1.5, CombatFormulas.evasion(50, 3), 1e-9);             // velocidad 50, maniobrabilidad 3
    }

    @Test
    void theHitChanceIsCappedAndHasNoFloor() {
        assertEquals(CombatFormulas.MAX_HIT_CHANCE, CombatFormulas.hitChance(1, 1, 1.2, 1, 1), 1e-9);
        assertEquals(0.75 * 0.8 * 0.5 * 1.5 * 0.9, CombatFormulas.hitChance(0.75, 0.9, 0.8, 0.5, 1.5), 1e-9);
        assertEquals(0.001, CombatFormulas.hitChance(0.01, 1, 0.5, 0.2, 1), 1e-9);
    }

    @Test
    void intelLockFactorGoesFromTheMinimumAtZeroToTheMaximumAtComplete() {
        assertEquals(CombatFormulas.MIN_INTEL_LOCK, CombatFormulas.intelLockFactor(0), 1e-9);
        assertEquals(CombatFormulas.MAX_INTEL_LOCK, CombatFormulas.intelLockFactor(95), 1e-9);   // completo: el máximo
        assertEquals(CombatFormulas.MAX_INTEL_LOCK, CombatFormulas.intelLockFactor(100), 1e-9);
        assertEquals(0.4 + 0.85 * 50 / 95, CombatFormulas.intelLockFactor(50), 1e-9);
    }

    @Test
    void missileDefenseGrowsWithTheLaunchDistance() {
        assertEquals(2.0 / 3.0, CombatFormulas.missileDefenseFactor(0), 1e-9);
        assertEquals(5.0 / 6.0, CombatFormulas.missileDefenseFactor(350), 1e-9);   // a medio camino
        assertEquals(1.0, CombatFormulas.missileDefenseFactor(700), 1e-9);
        assertEquals(1.0, CombatFormulas.missileDefenseFactor(2000), 1e-9);
    }

    @Test
    void slowMissilesAreEasierToDivert() {
        assertEquals(1.0, CombatFormulas.missileSpeedFactor(250), 1e-9);    // la referencia (torpedo)
        assertEquals(0.5, CombatFormulas.missileSpeedFactor(500), 1e-9);    // el doble de rápido: la mitad
        assertEquals(2.0, CombatFormulas.missileSpeedFactor(10), 1e-9);     // el tope
        assertEquals(1.0, CombatFormulas.missileSpeedFactor(0), 1e-9);      // sin velocidad
        // Bengalas del 60 % desde 700 u: torpedo (250) 60 %, el doble de rápido 30 %
        assertEquals(0.6, CombatFormulas.missileStopChance(0.6, 700, 250), 1e-9);
        assertEquals(0.3, CombatFormulas.missileStopChance(0.6, 700, 500), 1e-9);
    }

    @Test
    void theAntiAirGetsOneAttemptAtLaunchAndOnePerTickOfFlight() {
        assertEquals(1, CombatFormulas.interceptAttempts(0, 340));
        assertEquals(1, CombatFormulas.interceptAttempts(339, 340));
        assertEquals(2, CombatFormulas.interceptAttempts(340, 340));
        assertEquals(3, CombatFormulas.interceptAttempts(975, 340));
        assertEquals(3, CombatFormulas.interceptAttempts(650, 250));        // torpedo a su alcance
        assertEquals(1, CombatFormulas.interceptAttempts(500, 0));          // sin velocidad, uno
    }

    @Test
    void eachAttemptCanShootTheMissileDown() {
        assertEquals(0.3, CombatFormulas.interceptChance(0.3, 1), 1e-9);
        assertEquals(1 - 0.7 * 0.7, CombatFormulas.interceptChance(0.3, 2), 1e-9);
        assertEquals(1 - 0.7 * 0.7 * 0.7, CombatFormulas.antiAirStopChance(0.3, 975, 340), 1e-9);
        assertEquals(0, CombatFormulas.interceptChance(0.3, 0), 1e-9);
    }

    @Test
    void armorFactorHasAFloorAndACeiling() {
        assertEquals(1.0, CombatFormulas.armorFactor(80, 20), 1e-9);     // penetra de sobra
        assertEquals(0.6, CombatFormulas.armorFactor(10, 20), 1e-9);   // 20 % + 80 % × la mitad
        assertEquals(0.2 + 0.8 / 80, CombatFormulas.armorFactor(1, 80), 1e-9);   // el 20 % siempre entra
        assertEquals(1.0, CombatFormulas.armorFactor(5, 0), 1e-9);       // sin blindaje
    }
}
