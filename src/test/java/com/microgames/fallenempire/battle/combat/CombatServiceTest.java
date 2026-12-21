package com.microgames.fallenempire.battle.combat;

import static com.microgames.fallenempire.battle.combat.CombatFixtures.catalog;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.knownTo;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.shipClass;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.side;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.slot;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.stack;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.weapon;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.combat.CombatFixtures.FixedRandom;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ServicePriority;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.Tactic;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.mechanics.ammo.Ammo;

/** Combate activo y servicio de las bahías: reabastecer con un presupuesto de suministros o reparar, no las dos cosas. */
class CombatServiceTest {

    private final CombatEngine engine = new CombatEngine();

    private final BattleSide attacker = side(1L, SideRole.ATTACKER);
    private final BattleSide defender = side(2L, SideRole.DEFENDER);

    private final ShipClass support = shipClass(1L, "SUPPORT", 100, 50, 0, 20, 100, 1.0);
    private final ShipClass fighter = shipClass(2L, "FIGHTER", 100, 50, 0, 50, 100, 1.0);
    private final Weapon bay = bay();
    private final Weapon missile = ammoWeapon(5L, "MISSILE", 5, 4);   // cara: 5 suministros por munición
    private final Weapon gun = ammoWeapon(6L, "GUN", 1, 100);         // barata: 1

    /** Bahía: 50 de reparación y 100 suministros por nave. */
    private static Weapon bay() {
        Weapon w = weapon(9L, "BAY", 0, 0, 0);
        w.setRepairHull(50);
        w.setRepairShield(50);
        w.setResupplyBudget(100);
        return w;
    }

    private static Weapon ammoWeapon(long id, String code, double cost, int capacity) {
        Weapon w = weapon(id, code, 1, 1, 0);
        w.setAmmoCost(cost);
        w.setAmmoCapacity(capacity);
        return w;
    }

    @Test
    void activeCombatLastsItsTicksFromTheLastShot() {
        BattleStack s = stack(1L, attacker, fighter, 4, 1);
        assertFalse(ActiveCombat.inCombat(s, 5));
        ActiveCombat.mark(s, 5);
        assertTrue(ActiveCombat.inCombat(s, 5));
        assertTrue(ActiveCombat.inCombat(s, 5 + ActiveCombat.ACTIVE_COMBAT_TICKS - 1));
        assertFalse(ActiveCombat.inCombat(s, 5 + ActiveCombat.ACTIVE_COMBAT_TICKS));
    }

    @Test
    void theBudgetFillsTheDearestAmmoFirstAndTheRestGoesToTheNextWeapon() {
        attacker.setSupplies(1000);
        BattleStack s = withPriority(stack(10L, attacker, support, 4, 2), ServicePriority.RESUPPLY);   // 2 x 100 = 200
        BattleStack wing = emptyWing(11L);
        wing.setHullPool(150);                     // dañado, pero la táctica pide munición primero

        TurnReport r = resolve(List.of(s, wing, enemyFarAway()));

        // misiles: faltan 4 por nave x 2 naves x 5 = 40; con los 160 que sobran, 80 de cañón por nave (80 x 2 x 1)
        assertEquals(4, Ammo.reserve(wing, 1), 1e-9);
        assertEquals(80, Ammo.reserve(wing, 2), 1e-9);
        assertEquals(800, attacker.getSupplies(), 1e-9);
        assertEquals(150, wing.getHullPool(), 1e-9, "si reabastece, ese tick no repara");
        assertTrue(r.repairs().stream().anyMatch(x -> x.targetStackId() == 11L && x.supplies() == 200 && x.hull() == 0));
    }

    @Test
    void withNothingToRepairItResupplies() {
        attacker.setSupplies(1000);
        BattleStack s = stack(10L, attacker, support, 4, 2);    // por defecto, reparar primero
        BattleStack wing = emptyWing(11L);                       // intacto: no hay nada que reparar

        resolve(List.of(s, wing, enemyFarAway()));

        assertEquals(4, Ammo.reserve(wing, 1), 1e-9);
    }

    @Test
    void groupsInActiveCombatAreNotServiced() {
        attacker.setSupplies(1000);
        BattleStack s = withPriority(stack(10L, attacker, support, 4, 2), ServicePriority.RESUPPLY);
        BattleStack wing = emptyWing(11L);
        ActiveCombat.mark(wing, 1);

        resolve(List.of(s, wing, enemyFarAway()));

        assertEquals(0, Ammo.reserve(wing, 1), 1e-9);
        assertEquals(1000, attacker.getSupplies(), 1e-9);
    }

    @Test
    void anIdleBayRefuelsTheGroupsShortOfFuel() {
        attacker.setSupplies(1000);
        fighter.setFuelTankCost(3);                              // caza: 1 propulsor de 300 de empuje
        BattleStack s = stack(10L, attacker, support, 4, 2);
        BattleStack wing = stack(11L, attacker, fighter, 4, 2);   // intacto y con munición: nada más que hacer
        wing.setFuel(50);

        TurnReport r = resolve(List.of(s, wing, enemyFarAway()));

        assertEquals(100, wing.getFuel(), 1e-9);
        assertEquals(997, attacker.getSupplies(), 1e-9, "50 % de 2 depósitos de 3: 3 suministros");
        assertTrue(r.repairs().stream().anyMatch(x -> x.targetStackId() == 11L && x.fuel() == 50
                && x.fuelSupplies() == 3));
    }

    @Test
    void theBayRefuelsTheGroupItRepairs() {
        attacker.setSupplies(1000);
        fighter.setFuelTankCost(3);
        BattleStack s = stack(10L, attacker, support, 4, 2);
        BattleStack wing = stack(11L, attacker, fighter, 4, 2);
        wing.setHullPool(150);
        wing.setFuel(0);

        resolve(List.of(s, wing, enemyFarAway()));

        assertTrue(wing.getHullPool() > 150, "repara");
        assertEquals(100, wing.getFuel(), 1e-9, "y le llena el depósito");
        assertEquals(994, attacker.getSupplies(), 1e-9);
    }

    @Test
    void theFuelIsLimitedByTheSidesSupplies() {
        attacker.setSupplies(1.5);
        fighter.setFuelTankCost(3);
        BattleStack s = stack(10L, attacker, support, 4, 2);
        BattleStack wing = stack(11L, attacker, fighter, 4, 2);
        wing.setFuel(0);

        resolve(List.of(s, wing, enemyFarAway()));

        assertEquals(25, wing.getFuel(), 1e-9, "1,5 suministros a 0,06 por punto");
        assertEquals(0, attacker.getSupplies(), 1e-9);
    }

    @Test
    void theBaysUseNoAmmoAndDoNotResupplyThemselves() {
        attacker.setSupplies(1000);
        fighter.setFuelTankCost(3);
        bay.setAmmoCapacity(1000);
        bay.setAmmoCost(2);
        BattleStack s = stack(10L, attacker, support, 4, 2);
        Ammo.setMagazine(s, 2, 1);
        Ammo.setReserve(s, 2, 990);                 // munición de antes (las bahías ya no la gastan)
        BattleStack wing = stack(11L, attacker, fighter, 4, 2);
        wing.setFuel(50);                           // la bahía trabaja: le reposta

        TurnReport r = resolve(List.of(s, wing, enemyFarAway()));

        assertEquals(100, wing.getFuel(), 1e-9, "reposta");
        assertEquals(997, attacker.getSupplies(), 1e-9, "solo paga el combustible: no se reabastece a sí misma");
        assertEquals(1, Ammo.magazine(s, 2), 1e-9, "trabajar no gasta munición");
        assertEquals(990, Ammo.reserve(s, 2), 1e-9);
        assertTrue(r.repairs().stream().noneMatch(x -> x.targetStackId() == 10L));
    }

    /** 2 cazas con el cargador lleno y la reserva de sus dos armas vacía. */
    private BattleStack emptyWing(long id) {
        BattleStack wing = stack(id, attacker, fighter, 4, 2);
        Ammo.setMagazine(wing, 1, 1);
        Ammo.setReserve(wing, 1, 0);
        Ammo.setMagazine(wing, 2, 1);
        Ammo.setReserve(wing, 2, 0);
        return wing;
    }

    private static BattleStack withPriority(BattleStack s, ServicePriority priority) {
        Tactic t = new Tactic();
        t.setServicePriority(priority);
        s.setActiveTactic(t);
        return s;
    }

    private BattleStack enemyFarAway() {
        return stack(99L, defender, fighter, 8, 1);
    }

    private TurnReport resolve(List<BattleStack> stacks) {
        CombatState st = new CombatState(1, 4, List.of(attacker, defender), stacks, knownTo(stacks),
                new ArrayList<>(), List.of());
        return engine.resolve(st, catalog(List.of(slot(support, 2, bay, 1), slot(fighter, 1, missile, 1),
                slot(fighter, 2, gun, 1))), new FixedRandom());
    }
}
