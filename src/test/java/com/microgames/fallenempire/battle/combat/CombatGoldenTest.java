package com.microgames.fallenempire.battle.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.testsupport.GoldenFiles;

/**
 * Huella del combate (reestructuración, paso 0.1): la batalla de GoldenBattle, volcada tick a tick (informe, estado
 * de los grupos, inteligencia y pistas), se compara con src/test/resources/golden/combat.txt.
 *
 * Sirve de red para refactorizar: si cambia el resultado de la batalla, falla y dice la primera línea distinta
 * (GoldenFiles: uso, regeneración y redondeo a 6 decimales).
 */
class CombatGoldenTest {

    @Test
    void theBattleLeavesTheSameFootprint() {
        GoldenFiles.check("combat", new GoldenBattle().run());
    }

    @Test
    void theSameSeedGivesTheSameBattle() {
        assertEquals(new GoldenBattle().run(), new GoldenBattle().run());
    }
}
