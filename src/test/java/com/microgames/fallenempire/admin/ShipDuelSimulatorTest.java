package com.microgames.fallenempire.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.Weapon;

/** Duelo de la herramienta y ciclo de disparo de sus simuladores. */
class ShipDuelSimulatorTest {

    @Test
    void theScheduleFiresTheMagazineThenReloads() {
        Weapon w = cannon(10, 1000);                 // cargador 2, cadencia 1, recarga 1
        w.setAmmoCapacity(2);
        FireSchedule s = FireSchedule.withAmmo(w);   // reserva 2: dos cargadores en total
        int[] shots = new int[8];
        for (int t = 0; t < shots.length; t++) {
            shots[t] = s.fire(t);
        }
        // 0 y 1 disparan, 2 recarga, 3 y 4 disparan; luego sin munición
        assertEquals(List.of(1, 1, 0, 1, 1, 0, 0, 0), java.util.Arrays.stream(shots).boxed().toList());
        assertTrue(s.dry());
    }

    @Test
    void missilesWaitForTheirLockBetweenLaunches() {
        Weapon w = cannon(10, 1000);
        w.setMagazineSize(4);
        w.setLockTicks(3);
        FireSchedule s = FireSchedule.endless(w);
        assertEquals(1, s.fire(0));
        assertEquals(0, s.fire(1));
        assertEquals(0, s.fire(2));
        assertEquals(1, s.fire(3));
    }

    @Test
    void theStrongerGroupWinsAndKeepsShips() {
        ShipClass c = ship(1000);
        List<ShipClassWeapon> guns = List.of(slot(c, cannon(100, 1000)));
        ShipDuelSimulator.Result r = ShipDuelSimulator.simulate(new ShipDuelSimulator.Input(
                new ShipDuelSimulator.Side(c, guns, 10), new ShipDuelSimulator.Side(c, guns, 5), 0, 1.0));
        assertEquals("A", r.outcome());
        assertTrue(r.a().shipsLeft() > 0);
        assertEquals(0, r.b().shipsLeft());
        assertTrue(r.b().destroyedAt() > 0);
        assertEquals(100, r.curve().get(0).a(), 1e-9);
    }

    @Test
    void equalGroupsFallTogether() {
        ShipClass c = ship(1000);
        List<ShipClassWeapon> guns = List.of(slot(c, cannon(100, 1000)));
        ShipDuelSimulator.Result r = ShipDuelSimulator.simulate(new ShipDuelSimulator.Input(
                new ShipDuelSimulator.Side(c, guns, 5), new ShipDuelSimulator.Side(c, guns, 5), 0, 1.0));
        assertEquals("EMPATE", r.outcome());
    }

    @Test
    void outOfRangeNobodyFalls() {
        ShipClass c = ship(1000);
        List<ShipClassWeapon> guns = List.of(slot(c, cannon(100, 1000)));
        ShipDuelSimulator.Result r = ShipDuelSimulator.simulate(new ShipDuelSimulator.Input(
                new ShipDuelSimulator.Side(c, guns, 5), new ShipDuelSimulator.Side(c, guns, 5), 1500, 1.0));
        assertEquals("NADIE", r.outcome());
        assertFalse(r.timeLimit());
        assertFalse(r.a().weapons().get(0).inRange());
        assertEquals(0, r.a().damageDealt(), 1e-9);
    }

    @Test
    void theCurveIsCapped() {
        List<ShipDuelSimulator.Point> many = new java.util.ArrayList<>();
        for (int i = 0; i <= 1000; i++) {
            many.add(new ShipDuelSimulator.Point(i, 100, 100));
        }
        List<ShipDuelSimulator.Point> out = ShipDuelSimulator.downsample(many);
        assertEquals(ShipDuelSimulator.MAX_CURVE_POINTS, out.size());
        assertEquals(1000, out.get(out.size() - 1).tick());
    }

    private static Weapon cannon(double damage, int range) {
        Weapon w = new Weapon();
        w.setName("Cañón");
        w.setDamage(damage);
        w.setResolution(0);                          // sin resolución ni agilidad del blanco: acierta el 95 %
        w.setProjectileSpeed(10);
        w.setTrackingSpeed(10);
        w.setRangeUnits(range);
        w.setMagazineSize(2);
        w.setCadence(1);
        w.setCooldownTurns(1);
        w.setAmmoCapacity(1000);
        return w;
    }

    private static ShipClass ship(int hull) {
        ShipClass c = new ShipClass();
        c.setName("Nave");
        c.setSize(ShipSize.MEDIUM);
        c.setSignature(1000);
        c.setSpeed(0);
        c.setHull(hull);
        return c;
    }

    private static ShipClassWeapon slot(ShipClass c, Weapon w) {
        ShipClassWeapon l = new ShipClassWeapon();
        l.setShipClass(c);
        l.setWeapon(w);
        l.setMounts(1);
        l.setSlot(1);
        return l;
    }
}
