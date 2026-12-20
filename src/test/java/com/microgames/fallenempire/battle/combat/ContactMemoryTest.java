package com.microgames.fallenempire.battle.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.BattleContact;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;

class ContactMemoryTest {

    private static BattleStack cruisers(int ships) {
        ShipClass c = new ShipClass();
        c.setName("Crucero");
        c.setSize(ShipSize.MEDIUM);
        c.setHull(800);
        c.setShield(360);
        BattleStack s = new BattleStack();
        s.setShipClass(c);
        s.setShipCount(ships);
        s.setHullPool(800.0 * ships * 0.7);
        s.setShieldPool(360.0 * ships * 0.5);
        return s;
    }

    @Test
    void aFurtiveGroupLeavesNoNewMemory() {
        BattleContact c = new BattleContact();
        assertFalse(ContactMemory.record(c, cruisers(5), 14.9, 3, 4));
        assertEquals(0, c.getLastSeenTurn());
        assertNull(c.getSize());
    }

    @Test
    void eachLevelLeavesItsDataAndLowerInfoKeepsIt() {
        BattleStack s = cruisers(5);
        BattleContact c = new BattleContact();

        ContactMemory.record(c, s, 20, 3, 1);       // solo contacto: tamaño y zona
        assertEquals(ShipSize.MEDIUM, c.getSize());
        assertNull(c.getKnownClass());

        ContactMemory.record(c, s, 90, 4, 2);       // evaluando: clase, naves, casco y escudo
        assertSame(s.getShipClass(), c.getKnownClass());
        assertEquals(5, c.getCountSeen());
        assertEquals(70, c.getHullPercent());
        assertEquals(50, c.getShieldPercent());
        assertEquals(2, c.getStatusTurn());

        s.setShipCount(3);
        ContactMemory.record(c, s, 20, 5, 3);       // baja a solo contacto: se conserva lo anterior
        assertSame(s.getShipClass(), c.getKnownClass());
        assertEquals(5, c.getCountSeen());
        assertEquals(2, c.getCountTurn());
        assertEquals(3, c.getLastSeenTurn());
        assertEquals(5, c.getLastSeenZone());
    }

    @Test
    void theLostContactStaysTwentyTicks() {
        BattleContact c = new BattleContact();
        ContactMemory.record(c, cruisers(5), 40, 3, 5);
        assertFalse(ContactMemory.showsGhost(c, true, 6));   // aún se le ve
        assertTrue(ContactMemory.showsGhost(c, false, 6));
        assertTrue(ContactMemory.showsGhost(c, false, 25));
        assertFalse(ContactMemory.showsGhost(c, false, 26));
        assertFalse(ContactMemory.showsGhost(new BattleContact(), false, 6));   // nunca visto: no existe
    }
}
