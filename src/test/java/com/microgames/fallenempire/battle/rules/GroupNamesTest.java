package com.microgames.fallenempire.battle.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;

class GroupNamesTest {

    @Test
    void ownGroupsAreNumberedPerSideAndASplitGetsANewName() {
        BattleSide side = new BattleSide();
        BattleStack a = stack(side, "LIGHT_FIGHTER");
        BattleStack b = stack(side, "CRUISER");
        GroupNames.assign(a);
        GroupNames.assign(b);
        assertEquals("CL-1", a.getName());
        assertEquals("CR-2", b.getName());

        BattleStack part = StackManeuvers.split(a, 4);
        assertEquals("CL-3", part.getName());
        assertEquals("CL-1", a.getName());                 // el grupo que se queda conserva su nombre
    }

    @Test
    void enemyTagsAreStableUniqueAndRevealNothing() {
        Set<String> tags = new HashSet<>();
        for (long id = 1000; id < 1060; id++) {             // 60 grupos de una batalla
            String tag = GroupNames.enemy(12345L, 7L, id);
            assertTrue(tag.matches("[A-Z]\\d\\d"), tag);    // ni clase ni número real
            assertTrue(tags.add(tag), "indicativo repetido: " + tag);
        }
        assertEquals(GroupNames.enemy(12345L, 7L, 1000), GroupNames.enemy(12345L, 7L, 1000));
        // cada observador (y cada batalla) ve otros indicativos
        assertNotEquals(GroupNames.enemy(12345L, 7L, 1000), GroupNames.enemy(12345L, 8L, 1000));
    }

    private static BattleStack stack(BattleSide side, String classCode) {
        ShipClass c = new ShipClass();
        c.setCode(classCode);
        BattleStack s = new BattleStack();
        s.setSide(side);
        s.setShipClass(c);
        s.setShipCount(10);
        s.setHullPool(1000);
        s.setShieldPool(500);
        return s;
    }
}
