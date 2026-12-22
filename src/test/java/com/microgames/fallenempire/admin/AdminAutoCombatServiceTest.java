package com.microgames.fallenempire.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.warfare.rules.CombatGun;
import com.microgames.fallenempire.warfare.rules.CombatShip;

/** Calibración del combate automático: medias de varios combates con semillas distintas. */
class AdminAutoCombatServiceTest {

    private static final CombatShip SHIP = new CombatShip("A", "A", 200, 50, 0, 5, 100, "MEDIUM", 0, 100,
            List.of(new CombatGun("Cañón", 20, 5, 0, 0, 0, 0, false, 1, null)));

    @Test
    void aBiggerGroupAlwaysWins() {
        AdminAutoCombatService.AutoResult r = AdminAutoCombatService.simulate(SHIP, 30, SHIP, 10);
        assertEquals(AdminAutoCombatService.RUNS, r.winsA());
        assertEquals(0, r.shipsLeftB(), 1e-9);
        assertTrue(r.rounds() >= 1);
        assertEquals(95.0, r.hitA(), 1e-9, "sin resolución ni evasión, el tope");
    }

    @Test
    void equalGroupsSplitTheResults() {
        AdminAutoCombatService.AutoResult r = AdminAutoCombatService.simulate(SHIP, 10, SHIP, 10);
        assertEquals(AdminAutoCombatService.RUNS, r.winsA() + r.winsB() + r.draws());
        assertTrue(r.winsA() > 0 && r.winsB() > 0, "la suerte reparte: " + r);
    }
}
