package com.microgames.fallenempire.warfare.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

/** Combate automático: fórmulas, rondas deterministas, bajas, daño guardado y grupos que se retiran sin disparar. */
class AutoCombatTest {

    private static final CombatGun GUN = new CombatGun("Cañón", 10, 5, 0, 0, 0, 0, false, 1, null);

    private static CombatShip ship(String code, double hull, double shield, double armor, CombatGun... guns) {
        return new CombatShip(code, code, hull, shield, 0, armor, 100, "MEDIUM", 0, 100, List.of(guns));
    }

    @Test
    void sustainedFireFollowsCadenceMagazineAndCooldown() {
        assertEquals(1.0, AutoCombatFormulas.sustainedShotsPerTick(1, 1, 0), 1e-9);
        assertEquals(1.0, AutoCombatFormulas.sustainedShotsPerTick(0.5, 1, 0), 1e-9, "cargador de 1: uno por tick");
        assertEquals(2.0, AutoCombatFormulas.sustainedShotsPerTick(0.5, 4, 0), 1e-9, "dos disparos en el tick");
        assertEquals(3 / 5.0, AutoCombatFormulas.sustainedShotsPerTick(2, 3, 0), 1e-9, "uno cada dos ticks");
        assertEquals(4 / 6.0, AutoCombatFormulas.sustainedShotsPerTick(1, 4, 2), 1e-9, "cargador de 4, recarga 2");
    }

    @Test
    void hitChanceAndDamageFollowTheTacticalShapes() {
        assertEquals(0.75, AutoCombatFormulas.sizeFactor(100, 100), 1e-9);
        assertEquals(1.0, AutoCombatFormulas.sizeFactor(100, 0), 1e-9);
        assertEquals(1.0, AutoCombatFormulas.dodgeFactor(0, 0, 0), 1e-9, "sin evasión no esquiva");
        assertEquals(AutoCombatFormulas.MISSILE_HIT_CHANCE,
                AutoCombatFormulas.hitChance(new CombatGun("M", 1, 1, 0, 0, 0, 0, true, 1, null), ship("X", 1, 0, 0), 1));
        AutoCombatFormulas.Hit bare = AutoCombatFormulas.hit(100, 0, 0, 10, 0, 0);
        assertEquals(100 * (1 - AutoCombatFormulas.ARMOR_AFFECTED_SHARE), bare.hull(), 1e-9, "blindaje sin penetrar");
        AutoCombatFormulas.Hit shielded = AutoCombatFormulas.hit(100, 0, 0, 0, 1000, 1000);
        assertEquals(80, shielded.shield(), 1e-9);
        assertEquals(20, shielded.hull(), 1e-9, "lo que no afecta al escudo pasa al casco");
    }

    @Test
    void theSameSeedGivesTheSameRound() {
        List<CombatStack> a = List.of(new CombatStack(1, 1, ship("A", 50, 0, 0, GUN), 10, 0),
                new CombatStack(2, 2, ship("B", 50, 0, 0, GUN), 10, 0));
        List<CombatStack> b = List.of(new CombatStack(1, 1, ship("A", 50, 0, 0, GUN), 10, 0),
                new CombatStack(2, 2, ship("B", 50, 0, 0, GUN), 10, 0));
        AutoCombat.round(a, new Random(7));
        AutoCombat.round(b, new Random(7));
        assertEquals(a.get(0).count(), b.get(0).count());
        assertEquals(a.get(1).damage(), b.get(1).damage(), 1e-9);
        assertTrue(a.get(1).lost() > 0, "con 10 naves y 120 de daño por paso caen naves");
    }

    @Test
    void theStrongerSideWinsAndKeepsShips() {
        CombatStack big = new CombatStack(1, 1, ship("A", 1000, 20, 0, GUN), 30, 0);
        CombatStack small = new CombatStack(2, 2, ship("B", 1000, 20, 0, GUN), 10, 0);
        int rounds = AutoCombat.fight(List.of(big, small), new Random(1), AutoCombatFormulas.MAX_SIMULATED_ROUNDS);
        assertFalse(small.alive());
        assertTrue(big.count() > 15, "pierde pocas naves: " + big.count());
        assertTrue(rounds > 1, "dura varias rondas: " + rounds);
    }

    @Test
    void unarmedFleetsDoNotFightAndOwnFleetsAreNotTargets() {
        CombatShip hauler = ship("H", 100, 0, 0);
        assertFalse(AutoCombat.canFight(List.of(new CombatStack(1, 1, hauler, 5, 0), new CombatStack(2, 2, hauler, 5, 0))));
        assertFalse(AutoCombat.canFight(List.of(new CombatStack(1, 1, ship("A", 10, 0, 0, GUN), 5, 0),
                new CombatStack(2, 1, hauler, 5, 0))), "mismo dueño: no hay blanco");
    }

    @Test
    void aRetreatingGroupHoldsFireAndTakesHalfTheFire() {
        CombatStack shooter = new CombatStack(1, 1, ship("A", 1000, 0, 0, GUN), 10, 0);
        CombatStack fleeing = new CombatStack(2, 2, ship("B", 100000, 0, 0, GUN), 10, 0);
        fleeing.setHoldFire(true);
        AutoCombat.round(List.of(shooter, fleeing), new Random(3));
        assertEquals(0, shooter.damage(), 1e-9, "quien se retira no dispara");
        CombatStack standing = new CombatStack(2, 2, ship("B", 100000, 0, 0, GUN), 10, 0);
        AutoCombat.round(List.of(new CombatStack(1, 1, ship("A", 1000, 0, 0, GUN), 10, 0), standing), new Random(3));
        assertEquals(standing.damage() * AutoCombatFormulas.RETREAT_EXPOSURE, fleeing.damage(), 1e-6);
    }

    @Test
    void hullDamageBelowAShipIsKeptBetweenRounds() {
        CombatStack target = new CombatStack(2, 2, ship("B", 1_000_000, 0, 0), 3, 0);
        AutoCombat.round(List.of(new CombatStack(1, 1, ship("A", 10, 0, 0, GUN), 1, 0), target), new Random(1));
        assertEquals(3, target.count());
        double after = target.damage();
        assertTrue(after > 0);
        CombatStack again = new CombatStack(2, 2, target.ship(), target.count(), after);
        AutoCombat.round(List.of(new CombatStack(1, 1, ship("A", 10, 0, 0, GUN), 1, 0), again), new Random(1));
        assertTrue(again.damage() > after, "el daño se suma al guardado");
    }
}
