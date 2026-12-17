package com.microgames.fallenempire.battle.combat;

import static com.microgames.fallenempire.battle.combat.CombatFixtures.catalog;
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

/** Computadora de tiro: canales Prioritario, Oportunidad y Sostenido, una por arma, y la barra que se pierde al soltar. */
class CombatTrackingTest {

    private final CombatEngine engine = new CombatEngine();

    private final BattleSide attacker = side(1L, SideRole.ATTACKER);
    private final BattleSide defender = side(2L, SideRole.DEFENDER);

    // adquisición baja (0,2): nadie llega a disparar en estos turnos, solo se mira lo que siguen los canales
    private final ShipClass ship = shipClass(1L, "SHIP", 100, 0, 0, 50, 1000, 0.2);
    // penetración 10: blindaje 0 deja pasar todo, 11 un 91 % (menos de un 25 % peor) y 20 la mitad
    private final ShipClass bare = shipClass(2L, "BARE", 100, 0, 0, 50, 1000, 0.2);
    private final ShipClass plated = shipClass(3L, "PLATED", 100, 0, 11, 50, 1000, 0.2);
    private final ShipClass armored = shipClass(4L, "ARMORED", 100, 0, 20, 50, 1000, 0.2);
    private final Weapon gun = weapon(1L, "GUN", 1, 10, 1);
    private final ShipClassWeapon gunSlot = slot(ship, 1, gun, 1);

    @Test
    void eachChannelFollowsADifferentTargetAndTheRestAreNotTracked() {
        BattleStack a = stack(10L, attacker, ship, 4, 1);
        List<BattleStack> all = List.of(a, stack(20L, defender, bare, 4, 1), stack(21L, defender, bare, 4, 1),
                stack(22L, defender, bare, 4, 1), stack(23L, defender, bare, 4, 1));

        CombatState st = state(1, all, new ArrayList<>());
        engine.resolve(st, catalog(List.of(gunSlot)), new FixedRandom());

        Map<TrackingChannel, Long> channels = channels(st, a, 1);
        assertEquals(3, channels.size());
        assertEquals(3, channels.values().stream().distinct().count());   // tres blancos distintos, el cuarto sin barra
    }

    @Test
    void thePriorityChannelKeepsItsTargetUnlessTheNewOneIsAQuarterBetter() {
        // Turno 1: solo se ve el grupo con algo de blindaje; turno 2 aparece uno sin blindaje (un 15 % mejor): no
        // compensa cambiar, así que la barra sobre el primero sigue subiendo (el Sostenido lo adopta).
        BattleStack a = stack(10L, attacker, ship, 4, 1);
        BattleStack first = stack(20L, defender, plated, 4, 1);
        CombatState t1 = state(1, List.of(a, first), new ArrayList<>());
        engine.resolve(t1, catalog(List.of(gunSlot)), new FixedRandom());
        double rate = progress(t1, a, 1, first);
        assertTrue(rate > 0);

        BattleStack better = stack(21L, defender, bare, 4, 1);
        CombatState t2 = state(2, List.of(a, first, better), t1.acquisitions());
        engine.resolve(t2, catalog(List.of(gunSlot)), new FixedRandom());
        assertEquals(2 * rate, progress(t2, a, 1, first), 1e-9);
        assertEquals(TrackingChannel.SUSTAINED, row(t2, a, 1, first).getChannel());
    }

    @Test
    void thePriorityChannelSwitchesToAMuchBetterTargetAndLosesTheBar() {
        BattleStack a = stack(10L, attacker, ship, 4, 1);
        BattleStack first = stack(20L, defender, armored, 4, 1);   // la mitad de daño: el nuevo es el doble de bueno
        CombatState t1 = state(1, List.of(a, first), new ArrayList<>());
        engine.resolve(t1, catalog(List.of(gunSlot)), new FixedRandom());
        double rate = progress(t1, a, 1, first);

        BattleStack better = stack(21L, defender, bare, 4, 1);
        CombatState t2 = state(2, List.of(a, first, better), t1.acquisitions());
        engine.resolve(t2, catalog(List.of(gunSlot)), new FixedRandom());

        assertEquals(TrackingChannel.PRIORITY, row(t2, a, 1, better).getChannel());
        // la Oportunidad vuelve a seguir al primero, pero desde cero: la barra que tenía se perdió
        assertEquals(rate, progress(t2, a, 1, first), 1e-9);
    }

    @Test
    void theSustainedChannelAdoptsTheTargetWithTheMostBarWhenItsOwnIsGone() {
        BattleStack a = stack(10L, attacker, ship, 4, 1);
        BattleStack first = stack(20L, defender, plated, 4, 1);
        CombatState t1 = state(1, List.of(a, first), new ArrayList<>());
        engine.resolve(t1, catalog(List.of(gunSlot)), new FixedRandom());
        BattleStack second = stack(21L, defender, bare, 4, 1);
        CombatState t2 = state(2, List.of(a, first, second), t1.acquisitions());
        engine.resolve(t2, catalog(List.of(gunSlot)), new FixedRandom());
        double secondBar = progress(t2, a, 1, second);   // lo sigue otro canal desde el turno 2

        // el blanco del Sostenido desaparece: adopta el de más barra y la conserva
        CombatState t3 = state(3, List.of(a, second), t2.acquisitions());
        engine.resolve(t3, catalog(List.of(gunSlot)), new FixedRandom());
        assertEquals(TrackingChannel.SUSTAINED, row(t3, a, 1, second).getChannel());
        assertTrue(progress(t3, a, 1, second) > secondBar);
    }

    @Test
    void aTargetChosenByThePlayerMovesToTheSustainedChannelWithItsBarAndFreesTheOther() {
        // Turno 1: tres blancos, uno por canal. Turno 2: el jugador pide el del Prioritario: pasa al Sostenido con su
        // barra, el antiguo del Sostenido se suelta y el Prioritario busca otro. La petición se borra.
        BattleStack a = stack(10L, attacker, ship, 4, 1);
        List<BattleStack> enemies = List.of(stack(20L, defender, bare, 4, 1), stack(21L, defender, bare, 4, 1),
                stack(22L, defender, bare, 4, 1));
        List<BattleStack> all = new ArrayList<>(enemies);
        all.add(0, a);
        CombatState t1 = state(1, all, new ArrayList<>());
        engine.resolve(t1, catalog(List.of(gunSlot)), new FixedRandom());
        Map<TrackingChannel, Long> before = channels(t1, a, 1);
        BattleStack chosen = enemies.stream().filter(e -> e.getId().equals(before.get(TrackingChannel.PRIORITY)))
                .findFirst().orElseThrow();
        double bar = progress(t1, a, 1, chosen);

        a.setSlot1TargetRequest(chosen.getId());
        CombatState t2 = state(2, all, t1.acquisitions());
        engine.resolve(t2, catalog(List.of(gunSlot)), new FixedRandom());
        assertEquals(TrackingChannel.SUSTAINED, row(t2, a, 1, chosen).getChannel());
        assertEquals(2 * bar, progress(t2, a, 1, chosen), 1e-9);
        // el blanco que tenía el Sostenido se soltó: si otro canal lo vuelve a coger, empieza de cero
        BattleStack old = enemies.stream().filter(e -> e.getId().equals(before.get(TrackingChannel.SUSTAINED)))
                .findFirst().orElseThrow();
        BattleAcquisition oldRow = rowOrNull(t2, a, 1, old);
        assertTrue(oldRow == null || Math.abs(oldRow.getProgress() - bar) < 1e-9);
        assertNull(a.getSlot1TargetRequest());
    }

    @Test
    void aTargetNobodyFollowedStartsFromZeroInTheSustainedChannel() {
        BattleStack a = stack(10L, attacker, ship, 4, 1);
        List<BattleStack> enemies = List.of(stack(20L, defender, bare, 4, 1), stack(21L, defender, bare, 4, 1),
                stack(22L, defender, bare, 4, 1), stack(23L, defender, bare, 4, 1));
        List<BattleStack> all = new ArrayList<>(enemies);
        all.add(0, a);
        CombatState t1 = state(1, all, new ArrayList<>());
        engine.resolve(t1, catalog(List.of(gunSlot)), new FixedRandom());
        Map<TrackingChannel, Long> before = channels(t1, a, 1);
        BattleStack free = enemies.stream().filter(e -> !before.containsValue(e.getId())).findFirst().orElseThrow();
        double rate = progress(t1, a, 1, enemies.stream().filter(e -> before.containsValue(e.getId()))
                .findFirst().orElseThrow());

        a.setSlot1TargetRequest(free.getId());
        CombatState t2 = state(2, all, t1.acquisitions());
        engine.resolve(t2, catalog(List.of(gunSlot)), new FixedRandom());
        assertEquals(TrackingChannel.SUSTAINED, row(t2, a, 1, free).getChannel());
        assertEquals(rate, progress(t2, a, 1, free), 1e-9);
    }

    @Test
    void aTargetOutOfReachIsDroppedAndItsBarIsLost() {
        BattleStack a = stack(10L, attacker, ship, 4, 1);
        BattleStack d = stack(20L, defender, bare, 4, 1);
        CombatState t1 = state(1, List.of(a, d), new ArrayList<>());
        engine.resolve(t1, catalog(List.of(gunSlot)), new FixedRandom());
        double rate = progress(t1, a, 1, d);

        d.setZoneIndex(7);   // fuera del alcance del arma (1 zona)
        CombatState t2 = state(2, List.of(a, d), t1.acquisitions());
        engine.resolve(t2, catalog(List.of(gunSlot)), new FixedRandom());
        assertNull(rowOrNull(t2, a, 1, d));
        assertTrue(t2.droppedAcquisitions().stream().anyMatch(x -> x.getTargetStack() == d));

        d.setZoneIndex(4);   // vuelve: empieza de cero
        CombatState t3 = state(3, List.of(a, d), t2.acquisitions());
        engine.resolve(t3, catalog(List.of(gunSlot)), new FixedRandom());
        assertEquals(rate, progress(t3, a, 1, d), 1e-9);
    }

    @Test
    void eachWeaponHasItsOwnComputerAndBothMayFollowTheSameTarget() {
        Weapon cannon = weapon(2L, "CANNON", 1, 10, 1);
        ShipClassWeapon second = slot(ship, 2, cannon, 1);
        second.setAcquisition(0.4);   // la computadora del arma 2 fija el doble de rápido
        BattleStack a = stack(10L, attacker, ship, 4, 1);
        BattleStack d = stack(20L, defender, bare, 4, 1);

        CombatState st = state(1, List.of(a, d), new ArrayList<>());
        engine.resolve(st, catalog(List.of(gunSlot, second)), new FixedRandom());

        assertEquals(2 * progress(st, a, 1, d), progress(st, a, 2, d), 1e-9);
    }

    // ---------- Ayudas ----------

    private CombatState state(int turn, List<BattleStack> stacks, List<BattleAcquisition> locks) {
        return new CombatState(turn, 4, List.of(attacker, defender), stacks, knownTo(stacks), locks, List.of());
    }

    private static Map<TrackingChannel, Long> channels(CombatState st, BattleStack shooter, int slot) {
        return st.acquisitions().stream()
                .filter(x -> x.getAttackerStack() == shooter && x.getSlot() == slot)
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
