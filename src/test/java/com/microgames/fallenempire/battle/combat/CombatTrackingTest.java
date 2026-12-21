package com.microgames.fallenempire.battle.combat;

import static com.microgames.fallenempire.battle.combat.CombatFixtures.catalog;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.heldIntel;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.knownTo;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.shipClass;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.side;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.slot;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.stack;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.weapon;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.combat.CombatFixtures.FixedRandom;
import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.TrackingChannel;
import com.microgames.fallenempire.battle.entities.Weapon;

/**
 * Computadora de tiro del grupo: pool de pistas (principal, prioritaria y oportunidad) en la ranura 0, umbral de pista
 * de cada arma y fijación propia de los misiles, que se gasta al disparar.
 */
class CombatTrackingTest {

    private static final int POOL = BattleAcquisition.POOL_SLOT;

    private final CombatEngine engine = new CombatEngine();

    private final BattleSide attacker = side(1L, SideRole.ATTACKER);
    private final BattleSide defender = side(2L, SideRole.DEFENDER);

    // subida 0,2 por tick (× 1,25 con inteligencia completa): una pista tarda 4 ticks en llenarse
    private final ShipClass ship = shipClass(1L, "SHIP", 100, 0, 0, 50, 1000, 0.2);
    // penetración 10: blindaje 0 deja pasar todo, 11 un 91 % (poco mejor) y 20 la mitad (el doble de bueno)
    private final ShipClass bare = shipClass(2L, "BARE", 1000, 0, 0, 50, 1000, 0.2);
    private final ShipClass plated = shipClass(3L, "PLATED", 1000, 0, 11, 50, 1000, 0.2);
    private final ShipClass armored = shipClass(4L, "ARMORED", 1000, 0, 20, 50, 1000, 0.2);
    private final Weapon gun = weapon(1L, "GUN", 1, 10, 1);
    private final ShipClassWeapon gunSlot = slot(ship, 1, gun, 1);

    @Test
    void theGroupFollowsUpToThreeTargetsWithOnePoolForAllItsWeapons() {
        ShipClassWeapon second = slot(ship, 2, weapon(2L, "CANNON", 1, 10, 1), 1);
        BattleStack a = stack(10L, attacker, ship, 4, 1);
        List<BattleStack> all = List.of(a, stack(20L, defender, bare, 4, 1), stack(21L, defender, bare, 4, 1),
                stack(22L, defender, bare, 4, 1), stack(23L, defender, bare, 4, 1));

        CombatState st = state(1, all, new ArrayList<>());
        engine.resolve(st, catalog(List.of(gunSlot, second)), new FixedRandom());

        Map<TrackingChannel, Long> pool = pool(st, a);
        assertEquals(3, pool.size());
        assertEquals(3, pool.values().stream().distinct().count());   // tres blancos distintos, el cuarto sin pista
        // los cañones no tienen fijación propia: no hay filas en sus ranuras
        assertTrue(st.acquisitions().stream().noneMatch(x -> x.getAttackerStack() == a && x.getSlot() != POOL));
    }

    @Test
    void fewerTracksUseTheFirstRoles() {
        ShipClass small = shipClass(5L, "SMALL", 100, 0, 0, 50, 1000, 0.2);
        small.setTrackChannels(1);
        BattleStack a = stack(10L, attacker, small, 4, 1);
        List<BattleStack> all = List.of(a, stack(20L, defender, bare, 4, 1), stack(21L, defender, bare, 4, 1));

        CombatState st = state(1, all, new ArrayList<>());
        engine.resolve(st, catalog(List.of(slot(small, 1, gun, 1))), new FixedRandom());

        assertEquals(List.of(TrackingChannel.PRINCIPAL), List.copyOf(pool(st, a).keySet()));
    }

    @Test
    void thePrincipalKeepsItsTargetAndBarWhenASlightlyBetterOneAppears() {
        BattleStack a = stack(10L, attacker, ship, 4, 1);
        BattleStack first = stack(20L, defender, plated, 4, 1);
        CombatState t1 = state(1, List.of(a, first), new ArrayList<>());
        engine.resolve(t1, catalog(List.of(gunSlot)), new FixedRandom());
        double rate = progress(t1, a, POOL, first);
        assertTrue(rate > 0);
        assertEquals(TrackingChannel.PRINCIPAL, row(t1, a, POOL, first).getChannel());

        BattleStack better = stack(21L, defender, bare, 4, 1);   // un 10 % mejor: no compensa
        CombatState t2 = state(2, List.of(a, first, better), t1.acquisitions());
        engine.resolve(t2, catalog(List.of(gunSlot)), new FixedRandom());
        assertEquals(TrackingChannel.PRINCIPAL, row(t2, a, POOL, first).getChannel());
        assertEquals(2 * rate, progress(t2, a, POOL, first), 1e-9);
        assertEquals(TrackingChannel.PRIORITY, row(t2, a, POOL, better).getChannel());
    }

    @Test
    void aMuchBetterPriorityReplacesThePrincipalWhenItsBarCatchesUpAndNoBarIsLost() {
        BattleStack a = stack(10L, attacker, ship, 4, 1);
        BattleStack first = stack(20L, defender, armored, 4, 1);   // la mitad de daño: el nuevo es el doble de bueno
        List<BattleAcquisition> locks = new ArrayList<>();
        CombatState st = state(1, List.of(a, first), locks);
        engine.resolve(st, catalog(List.of(gunSlot)), new FixedRandom());

        BattleStack better = stack(21L, defender, bare, 4, 1);
        int turn = 2;
        for (; turn <= 10; turn++) {
            st = state(turn, List.of(a, first, better), st.acquisitions());
            engine.resolve(st, catalog(List.of(gunSlot)), new FixedRandom());
            if (row(st, a, POOL, better).getChannel() == TrackingChannel.PRINCIPAL) {
                break;
            }
            // mientras su barra no alcanza a la principal, la principal sigue con su blanco
            assertEquals(TrackingChannel.PRINCIPAL, row(st, a, POOL, first).getChannel());
        }
        assertTrue(turn <= 10, "la prioritaria nunca pasó a principal");
        // se cambian los papeles: el blanco anterior queda en la prioritaria con su barra llena
        assertEquals(TrackingChannel.PRIORITY, row(st, a, POOL, first).getChannel());
        assertEquals(1.0, progress(st, a, POOL, first), 1e-9);
    }

    @Test
    void theTargetChosenByThePlayerTakesThePriorityTrackWithItsBarAndThenThePrincipal() {
        BattleStack a = stack(10L, attacker, ship, 4, 1);
        List<BattleStack> enemies = List.of(stack(20L, defender, bare, 4, 1), stack(21L, defender, bare, 4, 1),
                stack(22L, defender, bare, 4, 1));
        List<BattleStack> all = new ArrayList<>(enemies);
        all.add(0, a);
        CombatState t1 = state(1, all, new ArrayList<>());
        engine.resolve(t1, catalog(List.of(gunSlot)), new FixedRandom());
        Map<TrackingChannel, Long> before = pool(t1, a);
        BattleStack chosen = byId(enemies, before.get(TrackingChannel.OPPORTUNITY));
        double bar = progress(t1, a, POOL, chosen);

        a.setPriorityTargetId(chosen.getId());
        CombatState t2 = state(2, all, t1.acquisitions());
        engine.resolve(t2, catalog(List.of(gunSlot)), new FixedRandom());
        // la oportunidad lo seguía: pasa a la prioritaria con su barra y, como su barra (la de oportunidad sube más
        // deprisa) ya alcanza a la de la principal, el blanco del jugador pasa a principal sin margen
        assertEquals(TrackingChannel.PRINCIPAL, row(t2, a, POOL, chosen).getChannel());
        assertTrue(progress(t2, a, POOL, chosen) > bar);
        assertEquals(chosen.getId(), a.getPriorityTargetId());   // se mantiene hasta que se cambie
    }

    @Test
    void thePlayersPriorityTargetIsForgottenWhenDestroyed() {
        BattleStack a = stack(10L, attacker, ship, 4, 1);
        BattleStack dead = stack(20L, defender, bare, 4, 0);
        BattleStack d = stack(21L, defender, bare, 4, 1);
        a.setPriorityTargetId(dead.getId());
        CombatState st = state(1, List.of(a, dead, d), new ArrayList<>());
        engine.resolve(st, catalog(List.of(gunSlot)), new FixedRandom());
        assertNull(a.getPriorityTargetId());
    }

    @Test
    void aTargetOutOfReachLosesItsBarGraduallyAndKeepsTheRestIfItComesBack() {
        BattleStack a = stack(10L, attacker, ship, 4, 1);
        BattleStack d = stack(20L, defender, bare, 4, 1);
        CombatState t1 = state(1, List.of(a, d), new ArrayList<>());
        engine.resolve(t1, catalog(List.of(gunSlot)), new FixedRandom());
        double rate = progress(t1, a, POOL, d);

        d.setZoneIndex(7);   // fuera del alcance del arma (1 zona)
        CombatState t2 = state(2, List.of(a, d), t1.acquisitions());
        engine.resolve(t2, catalog(List.of(gunSlot)), new FixedRandom());
        assertEquals(TrackingFormulas.decayed(rate, TrackingFormulas.DEFAULT_RETENTION), progress(t2, a, POOL, d), 1e-9);

        d.setZoneIndex(4);   // vuelve: sigue desde lo que le quedaba
        CombatState t3 = state(3, List.of(a, d), t2.acquisitions());
        engine.resolve(t3, catalog(List.of(gunSlot)), new FixedRandom());
        assertEquals(TrackingFormulas.decayed(rate, TrackingFormulas.DEFAULT_RETENTION) + rate, progress(t3, a, POOL, d), 1e-9);
    }

    @Test
    void eachComputerKeepsALostTrackWithItsOwnRetention() {
        ShipClass heavy = shipClass(8L, "HEAVYFC", 100, 0, 0, 50, 1000, 0.2);
        heavy.setTrackRetention(0.9);
        BattleStack a = stack(10L, attacker, heavy, 4, 1);
        BattleStack d = stack(20L, defender, bare, 4, 1);
        List<ShipClassWeapon> loadout = List.of(slot(heavy, 1, gun, 1));
        CombatState t1 = state(1, List.of(a, d), new ArrayList<>());
        engine.resolve(t1, catalog(loadout), new FixedRandom());
        double bar = progress(t1, a, POOL, d);

        d.setZoneIndex(7);
        CombatState t2 = state(2, List.of(a, d), t1.acquisitions());
        engine.resolve(t2, catalog(loadout), new FixedRandom());
        assertEquals(0.9 * bar, progress(t2, a, POOL, d), 1e-9);
    }

    @Test
    void theOpportunityTrackRisesWithItsComputersBonus() {
        ShipClass keen = shipClass(9L, "KEEN", 100, 0, 0, 50, 1000, 0.1);
        keen.setTrackOpportunityBonus(2.0);
        BattleStack a = stack(10L, attacker, keen, 4, 1);
        List<BattleStack> all = List.of(a, stack(20L, defender, bare, 4, 1), stack(21L, defender, bare, 4, 1),
                stack(22L, defender, bare, 4, 1));
        CombatState st = state(1, all, new ArrayList<>());
        engine.resolve(st, catalog(List.of(slot(keen, 1, gun, 1))), new FixedRandom());
        Map<TrackingChannel, Long> pool = pool(st, a);
        double principal = progress(st, a, POOL, byId(all, pool.get(TrackingChannel.PRINCIPAL)));
        double opportunity = progress(st, a, POOL, byId(all, pool.get(TrackingChannel.OPPORTUNITY)));
        assertEquals(2.0 * principal, opportunity, 1e-9);
    }

    @Test
    void aTrackWithAlmostNoBarLeftIsDropped() {
        BattleStack a = stack(10L, attacker, ship, 4, 1);
        BattleStack d = stack(20L, defender, bare, 4, 1);
        d.setZoneIndex(7);
        BattleAcquisition faint = new BattleAcquisition();
        faint.setAttackerStack(a);
        faint.setTargetStack(d);
        faint.setSlot(POOL);
        faint.setChannel(TrackingChannel.PRINCIPAL);
        faint.setProgress(0.06);   // retención 0,75 → 0,045, por debajo de 0,05
        List<BattleAcquisition> locks = new ArrayList<>(List.of(faint));

        CombatState st = state(1, List.of(a, d), locks);
        engine.resolve(st, catalog(List.of(gunSlot)), new FixedRandom());
        assertNull(rowOrNull(st, a, POOL, d));
        assertTrue(st.droppedAcquisitions().contains(faint));
    }

    @Test
    void eachWeaponFiresWhenTheTrackReachesItsOwnThreshold() {
        Weapon light = weapon(2L, "LIGHT", 1, 10, 1);
        light.setLockThreshold(0.25);
        Weapon heavy = weapon(3L, "HEAVY", 1, 10, 1);
        heavy.setLockThreshold(1.0);
        ShipClass two = shipClass(6L, "TWO", 100, 0, 0, 50, 1000, 0.2);
        BattleStack a = stack(10L, attacker, two, 4, 1);
        BattleStack d = stack(20L, defender, bare, 4, 1);
        List<ShipClassWeapon> loadout = List.of(slot(two, 1, light, 1), slot(two, 2, heavy, 1));

        CombatState st = state(1, List.of(a, d), new ArrayList<>());
        engine.resolve(st, catalog(loadout), new FixedRandom());
        // la pista sube 0,25 en el primer tick: el arma ligera ya dispara en el segundo; la pesada, cuando se llena
        st = state(2, List.of(a, d), st.acquisitions());
        engine.resolve(st, catalog(loadout), new FixedRandom());
        assertEquals(2, a.getSlot1FiredTurn());
        assertNull(a.getSlot2FiredTurn());
    }

    @Test
    void aMissileBuildsItsOwnLockFromTheTrackAndSpendsItWhenItFires() {
        Weapon missile = weapon(2L, "MISSILE", 1, 10, 1);
        missile.setLockThreshold(0.25);
        missile.setLockTicks(2);   // con la pista completa, 2 ticks
        ShipClass fighter = shipClass(7L, "FIGHTER", 100, 0, 0, 50, 1000, 0.8);   // pista llena en 1 tick
        BattleStack a = stack(10L, attacker, fighter, 4, 1);
        BattleStack d = stack(20L, defender, bare, 4, 1);
        List<ShipClassWeapon> loadout = List.of(slot(fighter, 1, missile, 1));

        CombatState st = state(1, List.of(a, d), new ArrayList<>());
        engine.resolve(st, catalog(loadout), new FixedRandom());
        BattleAcquisition lock = row(st, a, 1, d);
        assertEquals(TrackingChannel.WEAPON, lock.getChannel());
        assertNull(a.getSlot1FiredTurn());   // la pista está lista, pero la fijación propia aún no

        int fired = 0;
        for (int turn = 2; turn <= 6; turn++) {
            st = state(turn, List.of(a, d), st.acquisitions());
            engine.resolve(st, catalog(loadout), new FixedRandom());
            if (a.getSlot1FiredTurn() != null && a.getSlot1FiredTurn() == turn) {
                fired++;
                assertEquals(0.0, progress(st, a, 1, d), 1e-9);   // se gastó al disparar: vuelve a fijar desde cero
            }
        }
        // con la pista llena tarda 2 ticks en cada lanzamiento: dispara en tick alterno, no cada tick
        assertEquals(3, fired);   // ticks 2, 4 y 6
    }

    // ---------- Pista Objetivo (computadora de bombardeo) ----------

    /** Clase con la computadora de bombardeo: principal, prioritaria y objetivo. */
    private ShipClass bomber() {
        ShipClass c = shipClass(6L, "BOMBER", 100, 0, 0, 50, 1000, 0.2);
        c.setTrackTypes(List.of(TrackingChannel.PRINCIPAL, TrackingChannel.PRIORITY, TrackingChannel.OBJECTIVE));
        return c;
    }

    @Test
    void theObjectiveTrackFollowsOnlyTheMissionTargetAndTheOthersLeaveIt() {
        ShipClass bomber = bomber();
        BattleStack a = stack(10L, attacker, bomber, 4, 1);
        BattleStack weak = stack(20L, defender, armored, 4, 1);   // el que menos vale: nadie lo elegiría
        BattleStack b = stack(21L, defender, bare, 4, 1);
        BattleStack c = stack(22L, defender, bare, 4, 1);
        a.setMissionTargetId(weak.getId());

        CombatState st = state(1, List.of(a, weak, b, c), new ArrayList<>());
        engine.resolve(st, catalog(List.of(slot(bomber, 1, gun, 1))), new FixedRandom());

        Map<TrackingChannel, Long> pool = pool(st, a);
        assertEquals(weak.getId(), pool.get(TrackingChannel.OBJECTIVE));
        assertEquals(3, pool.size());
        assertEquals(3, pool.values().stream().distinct().count());   // la principal y la prioritaria, a los otros
        assertTrue(progress(st, a, POOL, weak) > 0);
        assertNull(pool.get(TrackingChannel.OPPORTUNITY));            // no la tiene su computadora
    }

    @Test
    void withoutAMissionTargetTheObjectiveTrackIsFreeAndIsDroppedWhenTheTargetGoes() {
        ShipClass bomber = bomber();
        BattleStack a = stack(10L, attacker, bomber, 4, 1);
        BattleStack t = stack(20L, defender, bare, 4, 1);
        BattleStack other = stack(21L, defender, bare, 4, 1);

        CombatState t1 = state(1, List.of(a, t, other), new ArrayList<>());
        engine.resolve(t1, catalog(List.of(slot(bomber, 1, gun, 1))), new FixedRandom());
        assertNull(pool(t1, a).get(TrackingChannel.OBJECTIVE));

        a.setMissionTargetId(t.getId());
        CombatState t2 = state(2, List.of(a, t, other), t1.acquisitions());
        engine.resolve(t2, catalog(List.of(slot(bomber, 1, gun, 1))), new FixedRandom());
        assertEquals(t.getId(), pool(t2, a).get(TrackingChannel.OBJECTIVE));

        a.setMissionTargetId(null);
        CombatState t3 = state(3, List.of(a, t, other), t2.acquisitions());
        engine.resolve(t3, catalog(List.of(slot(bomber, 1, gun, 1))), new FixedRandom());
        assertNull(pool(t3, a).get(TrackingChannel.OBJECTIVE));
    }

    @Test
    void theObjectiveTakesTheTargetFromThePrincipalWithItsBar() {
        ShipClass bomber = bomber();
        BattleStack a = stack(10L, attacker, bomber, 4, 1);
        BattleStack t = stack(20L, defender, bare, 4, 1);
        CombatState t1 = state(1, List.of(a, t), new ArrayList<>());
        engine.resolve(t1, catalog(List.of(slot(bomber, 1, gun, 1))), new FixedRandom());
        assertEquals(TrackingChannel.PRINCIPAL, row(t1, a, POOL, t).getChannel());
        double bar = progress(t1, a, POOL, t);

        a.setMissionTargetId(t.getId());
        CombatState t2 = state(2, List.of(a, t), t1.acquisitions());
        engine.resolve(t2, catalog(List.of(slot(bomber, 1, gun, 1))), new FixedRandom());
        assertEquals(TrackingChannel.OBJECTIVE, row(t2, a, POOL, t).getChannel());
        assertEquals(2 * bar, progress(t2, a, POOL, t), 1e-9);   // sigue subiendo, sin perder la barra
    }

    @Test
    void aComputerCanHaveMoreThanThreeTracks() {
        ShipClass big = shipClass(7L, "BIG", 100, 0, 0, 50, 1000, 0.2);
        big.setTrackTypes(List.of(TrackingChannel.POOL));
        BattleStack a = stack(10L, attacker, big, 4, 1);
        List<BattleStack> enemies = List.of(stack(20L, defender, bare, 4, 1), stack(21L, defender, bare, 4, 1),
                stack(22L, defender, bare, 4, 1), stack(23L, defender, bare, 4, 1));
        a.setMissionTargetId(enemies.get(3).getId());
        List<BattleStack> all = new ArrayList<>(enemies);
        all.add(0, a);

        CombatState st = state(1, all, new ArrayList<>());
        engine.resolve(st, catalog(List.of(slot(big, 1, gun, 1))), new FixedRandom());

        Map<TrackingChannel, Long> pool = pool(st, a);
        assertEquals(4, pool.size());
        assertEquals(4, pool.values().stream().distinct().count());
    }

    // ---------- Ayudas ----------

    private CombatState state(int turn, List<BattleStack> stacks, List<BattleAcquisition> locks) {
        return new CombatState(turn, 4, List.of(attacker, defender), stacks, knownTo(stacks), locks,
                heldIntel(List.of(attacker, defender), List.of()));
    }

    @Test
    void theStrikingBomberFiresItsTorpedoAtTheMissionTargetAndReportsIt() {
        ShipClass bomber = bomber();
        Weapon torpedo = weapon(3L, com.microgames.fallenempire.battle.missions.bombing.Bombing.STRIKE_WEAPON_CODE, 1, 10, 1);
        BattleStack a = stack(10L, attacker, bomber, 4, 1);
        BattleStack weak = stack(20L, defender, armored, 4, 1);   // el que menos daño espera: solo por la misión
        BattleStack b = stack(21L, defender, bare, 4, 1);
        com.microgames.fallenempire.battle.entities.OrderType order = new com.microgames.fallenempire.battle.entities.OrderType();
        order.setBehavior(com.microgames.fallenempire.battle.entities.OrderBehavior.BOMBING);
        a.setMissionOrder(order);
        a.setMissionPhase(com.microgames.fallenempire.battle.entities.MissionPhase.ON_STATION);
        a.setStatus(com.microgames.fallenempire.battle.entities.StackStatus.ON_MISSION);
        a.setMissionTargetId(weak.getId());
        List<ShipClassWeapon> loadout = List.of(slot(bomber, 1, torpedo, 1));

        List<BattleAcquisition> locks = new ArrayList<>();
        TurnReport first = null;
        for (int turn = 1; turn <= 8 && first == null; turn++) {
            CombatState st = state(turn, List.of(a, weak, b), locks);
            TurnReport r = engine.resolve(st, catalog(loadout), new FixedRandom());
            locks = st.acquisitions();
            if (r.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L)) {
                first = r;
            }
        }
        assertTrue(first != null, "llega a disparar");
        assertTrue(first.volleys().stream().filter(v -> v.shooterStackId() == 10L)
                .allMatch(v -> v.targetStackId().equals(weak.getId())), "al objetivo, no al que más daño espera");
        assertEquals(List.of(10L), first.struckMissionStackIds());
    }

    private static BattleStack byId(List<BattleStack> stacks, Long id) {
        return stacks.stream().filter(s -> s.getId().equals(id)).findFirst().orElseThrow();
    }

    private static Map<TrackingChannel, Long> pool(CombatState st, BattleStack shooter) {
        return st.acquisitions().stream()
                .filter(x -> x.getAttackerStack() == shooter && x.getSlot() == POOL)
                .collect(Collectors.toMap(BattleAcquisition::getChannel, x -> x.getTargetStack().getId()));
    }

    private static BattleAcquisition rowOrNull(CombatState st, BattleStack shooter, int slot, BattleStack target) {
        return st.acquisitions().stream()
                .filter(x -> x.getAttackerStack() == shooter && x.getSlot() == slot && x.getTargetStack() == target)
                .findFirst().orElse(null);
    }

    private static BattleAcquisition row(CombatState st, BattleStack shooter, int slot, BattleStack target) {
        BattleAcquisition a = rowOrNull(st, shooter, slot, target);
        assertTrue(a != null, "sin fila de fijación");
        return a;
    }

    private static double progress(CombatState st, BattleStack shooter, int slot, BattleStack target) {
        return row(st, shooter, slot, target).getProgress();
    }
}
