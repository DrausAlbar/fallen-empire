package com.microgames.fallenempire.battle.mechanics.ammo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.Weapon;

/** Munición: cargador, recarga desde la reserva, cadencia y arma sin munición. */
class AmmoTest {

    @Test
    void aNewGroupStartsWithAFullMagazineAndReserve() {
        BattleStack s = new BattleStack();
        Weapon w = weapon(4, 40, 1.0, 1);
        Ammo.init(s, 1, w);
        assertEquals(4, Ammo.magazine(s, 1), 1e-9);
        assertEquals(40, Ammo.reserve(s, 1), 1e-9);
    }

    @Test
    void anEmptyMagazineReloadsFromTheReserveAndWaitsItsReloadTime() {
        BattleStack s = new BattleStack();
        Weapon w = weapon(4, 40, 0.5, 1);
        Ammo.init(s, 1, w);
        assertEquals(2, Ammo.shotsPerTurn(w), "cadencia 0,5: dos disparos por turno");
        Ammo.consume(s, 1, 4);
        assertFalse(Ammo.loaded(s, 1));
        assertEquals(7, Ammo.reload(s, 1, w, 5, 6), "recarga 1: un turno sin disparar (lista en el 7)");
        assertEquals(4, Ammo.magazine(s, 1), 1e-9);
        assertEquals(36, Ammo.reserve(s, 1), 1e-9);
    }

    @Test
    void sustainedFireIsAMagazinePerCycle() {
        // cargador 4, un disparo por turno, recarga 2: disparos en 0, 1, 2 y 3, listo en el 6 -> 4 cada 6 turnos
        assertEquals(4.0 / 6, Ammo.sustainedShotsPerTurn(weapon(4, 40, 1.0, 2)), 1e-9);
        // cadencia 2: disparos en 0, 2, 4 y 6, recarga 2 -> 4 cada 9 turnos
        assertEquals(4.0 / 9, Ammo.sustainedShotsPerTurn(weapon(4, 40, 2.0, 2)), 1e-9);
        // cadencia 0,5: 24 disparos a 2 por turno en 12 turnos, recarga 1 -> 24 cada 13 turnos
        assertEquals(24.0 / 13, Ammo.sustainedShotsPerTurn(weapon(24, 96, 0.5, 1)), 1e-9);
        // cargador 1 sin recarga: uno por turno
        assertEquals(1.0, Ammo.sustainedShotsPerTurn(weapon(1, 10, 1.0, 0)), 1e-9);
    }

    @Test
    void withNoReserveTheWeaponRunsDry() {
        BattleStack s = new BattleStack();
        Weapon w = weapon(1, 0, 1.0, 0);
        Ammo.init(s, 2, w);
        Ammo.consume(s, 2, 1);
        assertEquals(3, Ammo.reload(s, 2, w, 2, 3), "sin reserva no recarga");
        assertTrue(Ammo.dry(s, 2));
    }

    @Test
    void aDefaultWeaponFiresEveryTurnLikeBefore() {
        Weapon w = weapon(1, 100, 1.0, 0);
        assertEquals(1, Ammo.shotsPerTurn(w));
        BattleStack s = new BattleStack();
        Ammo.init(s, 1, w);
        Ammo.consume(s, 1, 1);
        assertEquals(6, Ammo.reload(s, 1, w, 5, 6), "recarga 0: dispara también el turno siguiente");
        assertEquals(99, Ammo.reserve(s, 1), 1e-9);
    }

    private static Weapon weapon(int magazine, int capacity, double cadence, int reload) {
        Weapon w = new Weapon();
        w.setMagazineSize(magazine);
        w.setAmmoCapacity(capacity);
        w.setCadence(cadence);
        w.setCooldownTurns(reload);
        return w;
    }
}
