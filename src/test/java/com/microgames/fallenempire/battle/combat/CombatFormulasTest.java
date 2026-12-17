package com.microgames.fallenempire.battle.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CombatFormulasTest {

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

    @Test
    void informationLevelsAimInSteps() {
        assertEquals(0.0, CombatFormulas.infoLevelFactor(29.9), 1e-9);    // solo contacto: no dispara
        assertEquals(0.5, CombatFormulas.infoLevelFactor(30), 1e-9);      // posición fijada
        assertEquals(0.5, CombatFormulas.infoLevelFactor(59), 1e-9);
        assertEquals(0.8, CombatFormulas.infoLevelFactor(60), 1e-9);      // identificado
        assertEquals(1.0, CombatFormulas.infoLevelFactor(75), 1e-9);      // estado
        assertEquals(1.2, CombatFormulas.infoLevelFactor(90), 1e-9);      // información completa
        assertEquals(0.825, CombatFormulas.infoFactor(50), 1e-9);         // la fijación sigue siendo lineal
    }

    // ---------- Fuego focalizado y disperso ----------

    @Test
    void aQuarterOfTheShipsRoundedUpFireFocused() {
        assertEquals(3, CombatFormulas.focusShips(10));
        assertEquals(1, CombatFormulas.focusShips(4));
        assertEquals(2, CombatFormulas.focusShips(5));
        assertEquals(1, CombatFormulas.focusShips(3));
        assertEquals(1, CombatFormulas.focusShips(1));   // una nave sola concentra su fuego
        assertEquals(0, CombatFormulas.focusShips(0));
        assertEquals(5, CombatFormulas.focusShips(10, 2.0));  // Disparos concentrados: la mitad
        assertEquals(4, CombatFormulas.focusShips(4, 5.0));   // como mucho todas
    }

    @Test
    void theSignatureAgainstTheResolutionGivesThreeQuartersWhenEqual() {
        assertEquals(0.75, CombatFormulas.signatureFactor(40, 40), 1e-9);              // crucero contra artillería
        assertEquals(1 / (1 + 4.0 / 3), CombatFormulas.signatureFactor(20, 40), 1e-9);  // la mitad de firma: 43 %
        assertEquals(1 / (1 + 1.0 / 12), CombatFormulas.signatureFactor(80, 40), 1e-9); // el doble: 92 %
        assertTrue(CombatFormulas.signatureFactor(6, 40) < 0.07);                       // un caza ligero, casi nunca
        assertEquals(1.0, CombatFormulas.signatureFactor(5, 0), 1e-9);                  // sin resolución definida
    }

    @Test
    void theMiddleDistanceIsTheMostDangerous() {
        // artillería (proyectil 2, seguimiento 8, giro 1) contra un crucero (agilidad 0,6)
        assertEquals(1 / (1 + 0.0375 * 0.0375) / (1 + 0.36), CombatFormulas.dodgeFactor(0.6, 0, 2, 8, 1), 1e-9);
        double ideal = CombatFormulas.dodgeFactor(0.6, 3, 2, 8, 1);
        assertTrue(ideal > CombatFormulas.dodgeFactor(0.6, 1, 2, 8, 1));
        assertTrue(ideal > CombatFormulas.dodgeFactor(0.6, 5, 2, 8, 1));
        assertEquals(3.0, CombatFormulas.idealDistance(2, 8, 1), 1e-9);
        assertEquals(0.0, CombatFormulas.idealDistance(10, 2, 20), 1e-9);   // autocañón: su zona
        assertEquals(1.0, CombatFormulas.dodgeFactor(0, 2, 2, 8, 1), 1e-9); // un blanco quieto no esquiva
        assertEquals(0.0, CombatFormulas.dodgeFactor(1, 0, 0, 8, 1), 1e-9); // sin perfil no acierta a un blanco ágil
    }

    @Test
    void theHitChanceIsCappedAndHasNoFloor() {
        assertEquals(CombatFormulas.MAX_HIT_CHANCE, CombatFormulas.hitChance(1, 1.2, 1, 1), 1e-9);
        assertEquals(0.75 * 0.8 * 0.5 * 1.5, CombatFormulas.hitChance(0.75, 0.8, 0.5, 1.5), 1e-9);
        assertEquals(0.001, CombatFormulas.hitChance(0.01, 0.5, 0.2, 1), 1e-9);
    }

    @Test
    void infoFactorGoesFromTheMinimumAtTheFloorToTheMaximum() {
        assertEquals(CombatFormulas.MIN_INFO_ACCURACY, CombatFormulas.infoFactor(InfoFormulas.INFO_FLOOR), 1e-9);
        assertEquals(CombatFormulas.MIN_INFO_ACCURACY, CombatFormulas.infoFactor(0), 1e-9);
        assertEquals(CombatFormulas.MAX_INFO_ACCURACY, CombatFormulas.infoFactor(100), 1e-9);
        assertEquals(0.825, CombatFormulas.infoFactor(50), 1e-9);
        assertEquals(CombatFormulas.MAX_INFO_ACCURACY, CombatFormulas.infoFactor(90), 1e-9);   // completa: el máximo
    }

    @Test
    void missileDefenseGrowsWithTheLaunchDistance() {
        assertEquals(2.0 / 3.0, CombatFormulas.missileDefenseFactor(0), 1e-9);
        assertEquals(5.0 / 6.0, CombatFormulas.missileDefenseFactor(1), 1e-9);
        assertEquals(1.0, CombatFormulas.missileDefenseFactor(2), 1e-9);
        assertEquals(1.0, CombatFormulas.missileDefenseFactor(4), 1e-9);
        // el antiaéreo de un destructor: 40 % desde su misma zona, 60 % desde 2 zonas
        assertEquals(0.4, CombatFormulas.INTERCEPT_MAX_CHANCE * CombatFormulas.missileDefenseFactor(0), 1e-9);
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
