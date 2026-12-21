package com.microgames.fallenempire.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.mechanics.ammo.Ammo;
import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.Weapon;

/** Simulador de un arma de la herramienta: mismas fórmulas que el motor para una montura contra una nave. */
class WeaponSimulatorTest {

    @Test
    void aStillTargetOfTheWeaponsResolutionIsHitThreeTimesOutOfFour() {
        Weapon w = cannon(100, 4800);
        ShipClass c = ship(4800, 0);
        WeaponSimulator.Result r = WeaponSimulator.simulate(input(w, c, 4800, 400));
        assertTrue(r.inRange());
        assertEquals(0.75, r.sizeFactor(), 1e-9);
        assertEquals(1.0, r.dodgeFactor(), 1e-9);    // sin velocidad no esquiva
        assertEquals(0.75, r.hitChance(), 1e-9);
    }

    @Test
    void aSmallerSignatureIsHarderToHit() {
        Weapon w = cannon(100, 4800);
        ShipClass c = ship(4800, 0);
        double big = WeaponSimulator.simulate(input(w, c, 4800, 400)).hitChance();
        double small = WeaponSimulator.simulate(input(w, c, 2400, 400)).hitChance();
        assertTrue(small < big);
        assertEquals(CombatFormulas.sizeFactor(2400, 4800), small, 1e-9);
    }

    @Test
    void beyondItsRangeTheWeaponDoesNotHit() {
        Weapon w = cannon(100, 4800);
        WeaponSimulator.Result r = WeaponSimulator.simulate(input(w, ship(4800, 0), 4800, 2000));
        assertFalse(r.inRange());
        assertEquals(0, r.hitChance(), 1e-9);
        assertEquals(0, r.killChanceInRound(), 1e-9);
    }

    @Test
    void expectedShotsAndTicksFollowFromHitsHitChanceAndCadence() {
        Weapon w = cannon(100, 4800);
        ShipClass c = ship(4800, 0);
        c.setHull(300);                              // 3 impactos (sin escudo ni blindaje)
        WeaponSimulator.Result r = WeaponSimulator.simulate(input(w, c, 4800, 400));
        assertEquals(3, r.hitsToKill());
        assertEquals(3 / 0.75, r.expectedShots(), 1e-9);
        assertEquals(3 / 0.75 / Ammo.sustainedShotsPerTurn(w), r.expectedTicks(), 1e-9);
    }

    @Test
    void shotsInAWindowFollowTheMagazineAndTheReload() {
        Weapon w = cannon(100, 4800);                // cargador 4, cadencia 1, recarga 2: 4 disparos cada 6 ticks
        assertEquals(4, WeaponSimulator.shotsIn(w, 6));
        assertEquals(40, WeaponSimulator.shotsIn(w, 60));
        assertEquals(Ammo.sustainedShotsPerTurn(w) * 60, WeaponSimulator.shotsIn(w, 60), 1e-9);
        Weapon flak = cannon(10, 135);               // dos disparos por tick, cargador 24, recarga 1: 24 cada 13
        flak.setCadence(0.5);
        flak.setMagazineSize(24);
        flak.setCooldownTurns(1);
        assertEquals(24, WeaponSimulator.shotsIn(flak, 13));
    }

    @Test
    void theKillChanceIsBinomial() {
        assertEquals(1 - 0.25 * 0.25, WeaponSimulator.atLeast(2, 0.75, 1), 1e-9);
        assertEquals(0.75 * 0.75, WeaponSimulator.atLeast(2, 0.75, 2), 1e-9);
        assertEquals(0, WeaponSimulator.atLeast(2, 0.75, 3), 1e-9);
        assertEquals(1, WeaponSimulator.atLeast(5, 0.3, 0), 1e-9);
    }

    @Test
    void flaresDivertMissilesMoreFromAfar() {
        Weapon missile = cannon(90, 2400);
        missile.setInterceptable(true);
        missile.setMissileSpeed(CombatFormulas.MISSILE_REFERENCE_SPEED);
        ShipClass c = ship(120, 0);
        WeaponSimulator.Result close = WeaponSimulator.simulate(new WeaponSimulator.Input(missile, c, 120, 1, 0, 1, 0.6));
        WeaponSimulator.Result far = WeaponSimulator.simulate(new WeaponSimulator.Input(missile, c, 120, 1, 700, 1, 0.6));
        assertTrue(close.missile());
        assertEquals(0.6 * CombatFormulas.MISSILE_DEFENSE_CLOSE_FACTOR, close.flareStop(), 1e-9);
        assertEquals(0.6, far.flareStop(), 1e-9);
        assertEquals(1 - 0.6, far.hitChance(), 1e-9);
    }

    @Test
    void theCurveRunsFromZeroToTheRange() {
        Weapon w = cannon(100, 4800);
        w.setRangeUnits(1020);
        WeaponSimulator.Result r = WeaponSimulator.simulate(input(w, ship(4800, 0), 4800, 0));
        assertEquals(0, r.curve().get(0).distance());
        assertEquals(1020, r.curve().get(r.curve().size() - 1).distance());
    }

    private static WeaponSimulator.Input input(Weapon w, ShipClass c, double signature, int distance) {
        return new WeaponSimulator.Input(w, c, signature, 5, distance, 1.0, 0);
    }

    private static Weapon cannon(double damage, double resolution) {
        Weapon w = new Weapon();
        w.setDamage(damage);
        w.setResolution(resolution);
        w.setProjectileSpeed(10);
        w.setTrackingSpeed(10);
        w.setRangeUnits(1000);
        w.setMagazineSize(4);
        w.setCadence(1);
        w.setCooldownTurns(2);
        return w;
    }

    private static ShipClass ship(int signature, int speed) {
        ShipClass c = new ShipClass();
        c.setSize(ShipSize.MEDIUM);
        c.setSignature(signature);
        c.setSpeed(speed);
        c.setManeuverability(1);
        c.setHull(1000);
        return c;
    }
}
