package com.microgames.fallenempire.warfare.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.fleet.ShipCosts;

class DefenseRulesTest {

    @Test
    void unitsAreLevelTimesPerLevelMinusLost() {
        assertEquals(6, DefenseRules.units(3, 2, 0));
        assertEquals(4, DefenseRules.units(3, 2, 2));
        assertEquals(0, DefenseRules.units(1, 2, 5), "nunca negativas");
        assertEquals(0, DefenseRules.units(2, -1, 0));
    }

    @Test
    void repairRecoversOneUnitPerPulse() {
        assertEquals(3 - DefenseRules.REPAIR_UNITS_PER_PULSE, DefenseRules.afterRepair(3));
        assertEquals(0, DefenseRules.afterRepair(0));
    }

    @Test
    void staticClassesAreNotBuiltInShipyards() {
        ShipClass gun = new ShipClass();
        gun.setSpeed(0);
        ShipClass ship = new ShipClass();
        ship.setSpeed(3);
        assertFalse(ShipCosts.buildable(gun));
        assertTrue(ShipCosts.buildable(ship));
    }
}