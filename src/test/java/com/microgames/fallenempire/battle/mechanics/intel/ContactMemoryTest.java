package com.microgames.fallenempire.battle.mechanics.intel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.BattleContact;
import com.microgames.fallenempire.battle.entities.BattleGhost;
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
        assertFalse(ContactMemory.record(c, cruisers(5), 19.9, 3, 4));
        assertEquals(0, c.getLastSeenTurn());
        assertNull(c.getSize());
    }

    @Test
    void contactAloneDoesNotRevealTheSize() {
        BattleContact c = new BattleContact();
        assertTrue(ContactMemory.record(c, cruisers(5), 20, 3, 1));
        assertNull(c.getSize());                   // el tamaño es de Posicionando
        assertEquals(1, c.getLastSeenTurn());
        ContactMemory.record(c, cruisers(5), 40, 3, 2);
        assertEquals(ShipSize.MEDIUM, c.getSize());
    }

    @Test
    void eachLevelLeavesItsDataAndLowerInfoKeepsIt() {
        BattleStack s = cruisers(5);
        BattleContact c = new BattleContact();

        ContactMemory.record(c, s, 40, 3, 1);       // posicionando: tamaño y zona
        assertEquals(ShipSize.MEDIUM, c.getSize());
        assertNull(c.getKnownClass());
        assertNull(c.getCountSeen());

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
    void countHullAndShieldExpireAfterFifteenTicks() {
        BattleContact c = new BattleContact();
        ContactMemory.record(c, cruisers(5), 90, 3, 10);
        assertFalse(ContactMemory.expire(c, 25));   // 15 UT: aún vale
        assertEquals(5, c.getCountSeen());
        assertTrue(ContactMemory.expire(c, 26));    // 16 UT: caduca
        assertNull(c.getCountSeen());
        assertNull(c.getCountInfo());
        assertNull(c.getCountTurn());
        assertNull(c.getHullPercent());
        assertNull(c.getShieldPercent());
        assertNull(c.getStatusTurn());
        assertNotNull(c.getKnownClass());           // la clase se mantiene
        assertEquals(ShipSize.MEDIUM, c.getSize());
        assertFalse(ContactMemory.expire(c, 40));   // nada más que borrar
    }

    @Test
    void freshTellsIfALastDatumStillCounts() {
        assertTrue(ContactMemory.fresh(10, 25));
        assertFalse(ContactMemory.fresh(10, 26));
        assertFalse(ContactMemory.fresh(null, 10));
    }

    @Test
    void theLostContactStaysFifteenTicks() {
        BattleContact c = new BattleContact();
        ContactMemory.record(c, cruisers(5), 40, 3, 5);
        assertFalse(ContactMemory.showsGhost(c, true, 6));   // aún se le ve
        assertTrue(ContactMemory.showsGhost(c, false, 6));
        assertTrue(ContactMemory.showsGhost(c, false, 20));
        assertFalse(ContactMemory.showsGhost(c, false, 21));
        assertFalse(ContactMemory.showsGhost(new BattleContact(), false, 6));   // nunca visto: no existe
    }

    @Test
    void aGroupReappearsOnlyAfterBeingFurtiveAtLeastOneTick() {
        BattleContact c = new BattleContact();
        assertFalse(ContactMemory.reappears(c, 5));          // nunca visto: es nuevo, no reaparece
        ContactMemory.record(c, cruisers(5), 40, 3, 5);
        assertFalse(ContactMemory.reappears(c, 6));          // visto sin interrupción
        assertTrue(ContactMemory.reappears(c, 7));           // un turno furtivo en medio
    }

    @Test
    void theReappearingGroupLeavesItsGhostAndComesBackAsANewContact() {
        BattleContact c = new BattleContact();
        c.setTargetStackId(42L);
        ContactMemory.record(c, cruisers(5), 90, 3, 5);

        BattleGhost g = ContactMemory.toGhost(c);
        assertEquals(42L, g.getTargetStackId());
        assertEquals(0, g.getAlias());
        assertEquals(ShipSize.MEDIUM, g.getSize());
        assertNotNull(g.getKnownClass());
        assertEquals(5, g.getLastSeenTurn());
        assertEquals(3, g.getLastSeenZone());
        assertEquals(5, g.getCountSeen());

        ContactMemory.forget(c);
        assertEquals(1, c.getAlias());                       // otro indicativo
        assertNull(c.getSize());
        assertNull(c.getKnownClass());
        assertNull(c.getCountSeen());
        assertNull(c.getStatusTurn());
    }

    @Test
    void ghostAliveCountsFromTheLastSighting() {
        assertTrue(ContactMemory.ghostAlive(5, 20));
        assertFalse(ContactMemory.ghostAlive(5, 21));
        assertFalse(ContactMemory.ghostAlive(0, 1));
    }
}
