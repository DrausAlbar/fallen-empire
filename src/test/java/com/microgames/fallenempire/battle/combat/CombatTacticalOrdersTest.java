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
import com.microgames.fallenempire.battle.entities.BattleActiveModifier;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ModifierOperation;
import com.microgames.fallenempire.battle.entities.ModifierSource;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.Weapon;

/** Órdenes tácticas en el combate: la artillería retiene el fuego y REVEAL cambia lo que delata cada disparo. */
class CombatTacticalOrdersTest {

    private final CombatEngine engine = new CombatEngine();

    private final BattleSide attacker = side(1L, SideRole.ATTACKER);
    private final BattleSide defender = side(2L, SideRole.DEFENDER);

    private final ShipClass ship = shipClass(1L, "SHIP", 100, 50, 10, 50, 1000, 1.0);

    @Test
    void aMobileArtilleryFiresItsLongWeaponOnItsTurn() {
        Weapon gun = weapon(1L, "GUN", 10, 10, 1);
        BattleStack a = stack(10L, attacker, ship, 4, 5);
        a.setBarrageTurn(3);

        TurnReport waiting = engine.resolve(state(2, List.of(a, stack(20L, defender, ship, 4, 5)), List.of()),
                catalog(List.of(slot(ship, 2, gun, 2))), new FixedRandom());
        assertTrue(waiting.volleys().stream().noneMatch(v -> v.shooterStackId() == 10L));

        TurnReport firing = engine.resolve(state(3, List.of(a, stack(21L, defender, ship, 4, 5)), List.of()),
                catalog(List.of(slot(ship, 2, gun, 2))), new FixedRandom());
        assertTrue(firing.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L));
    }

    @Test
    void aMobileArtilleryOnlyUsesItsShortWeaponToReturnFire() {
        BattleStack a = stack(10L, attacker, ship, 4, 5);
        a.setBarrageTurn(5);
        assertFalse(CombatEngine.mobileArtilleryFires(a, 1, 3));
        assertFalse(CombatEngine.mobileArtilleryFires(a, 2, 3), "el arma 2 espera a su turno");
        a.setLastAttackedTurn(2);
        assertTrue(CombatEngine.mobileArtilleryFires(a, 1, 3), "le dispararon el turno anterior: devuelve el fuego");
        assertTrue(CombatEngine.mobileArtilleryFires(a, 2, 5));
    }

    @Test
    void theRevealStatScalesTheGainAndRaisesTheCapOnlyAboveOne() {
        double quiet = infoAfterFiring(0, 0, 1.0);
        assertEquals(quiet + 4, infoAfterFiring(8, 100, 0.5), 1e-9);          // la artillería delata la mitad
        assertEquals(quiet + 8, infoAfterFiring(4, quiet + 5, 2.0), 1e-9);    // atraer el fuego: el doble, con más tope
        assertEquals(quiet + 2, infoAfterFiring(8, quiet + 2, 0.5), 1e-9);    // por debajo de 1 el tope no baja
    }

    /** Información del defensor sobre el atacante tras un turno en que el atacante dispara con REVEAL = factor. */
    private double infoAfterFiring(double gain, double cap, double factor) {
        ship.setSensors(20);                // sensores flojos: lo que se sabe del que dispara no se satura
        Weapon w = weapon(9L, "REVEAL", 10, 10, 1);
        w.setRevealGain(gain);
        w.setRevealCap(cap);
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);
        CombatState st = state(1, List.of(a, d), factor == 1.0 ? List.of() : List.of(reveal(a, factor)));
        st.visibilities().stream()
                .filter(v -> v.getObserverSide() == defender && v.getTargetStack() == a)
                .forEach(v -> v.setInfo(20));

        TurnReport r = engine.resolve(st, catalog(List.of(slot(ship, 1, w, 2))), new FixedRandom());

        assertTrue(r.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L));
        return st.visibilities().stream()
                .filter(v -> v.getObserverSide() == defender && v.getTargetStack() == a)
                .findFirst().orElseThrow().getInfo();
    }

    @Test
    void infoLossMakesTheEnemyForgetFaster() {
        double normal = infoAfterLosingSight(1.0);
        double evasive = infoAfterLosingSight(2.0);
        assertTrue(normal < 90);                  // lejos y con malos sensores, la información baja
        assertTrue(evasive < normal);             // con INFO_LOSS baja más deprisa
    }

    /** Información del defensor sobre el atacante (90 al empezar) tras un turno lejos, con INFO_LOSS = factor. */
    private double infoAfterLosingSight(double factor) {
        ShipClass blind = shipClass(2L, "BLIND", 100, 50, 10, 50, 10, 0.1);
        BattleStack a = stack(10L, attacker, blind, 1, 5);
        BattleStack d = stack(20L, defender, blind, 7, 5);
        BattleActiveModifier loss = reveal(a, factor);
        loss.setStat(ModifierStat.INFO_LOSS);
        CombatState st = state(1, List.of(a, d), factor == 1.0 ? List.of() : List.of(loss));
        st.visibilities().stream()
                .filter(v -> v.getObserverSide() == defender && v.getTargetStack() == a)
                .forEach(v -> v.setInfo(90));
        engine.resolve(st, catalog(List.of()), new FixedRandom());
        return st.visibilities().stream()
                .filter(v -> v.getObserverSide() == defender && v.getTargetStack() == a)
                .findFirst().orElseThrow().getInfo();
    }

    @Test
    void airSuperiorityKeepsTheWeaponsInTheirOwnZone() {
        Weapon gun = weapon(1L, "GUN", 10, 10, 1);
        BattleStack a = stack(10L, attacker, ship, 4, 5);
        BattleStack far = stack(20L, defender, ship, 5, 5);
        TurnReport free = engine.resolve(state(1, List.of(a, far), List.of()),
                catalog(List.of(slot(ship, 1, gun, 2))), new FixedRandom());
        assertTrue(free.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L));   // sin la orden, llega a 1 zona

        BattleStack a2 = stack(11L, attacker, ship, 4, 5);
        BattleActiveModifier reach = reveal(a2, 0.0);
        reach.setStat(ModifierStat.REACH);
        TurnReport limited = engine.resolve(state(1, List.of(a2, stack(21L, defender, ship, 5, 5)), List.of(reach)),
                catalog(List.of(slot(ship, 1, gun, 2))), new FixedRandom());
        assertTrue(limited.volleys().stream().noneMatch(v -> v.shooterStackId() == 11L));

        BattleStack a3 = stack(12L, attacker, ship, 4, 5);
        BattleActiveModifier reach3 = reveal(a3, 0.0);
        reach3.setStat(ModifierStat.REACH);
        TurnReport near = engine.resolve(state(1, List.of(a3, stack(22L, defender, ship, 4, 5)), List.of(reach3)),
                catalog(List.of(slot(ship, 1, gun, 2))), new FixedRandom());
        assertTrue(near.volleys().stream().anyMatch(v -> v.shooterStackId() == 12L));   // en su zona sí dispara
    }

    @Test
    void supportFireTracksAgileTargetsBetterOnlyAtItsDestination() {
        assertEquals(0, supportHits(1.0, 0));                       // sin la orden, el blanco ágil lo esquiva
        assertTrue(supportHits(2.0, 0) > 0);                       // con seguimiento x2 le acierta
        assertEquals(0, supportHits(2.0, 2));                       // antes de llegar (empieza el turno 2) no vale
    }

    /**
     * Impactos de un cañón lento (proyectil 1, seguimiento 1, giro 10) a 1 zona contra un blanco de agilidad 2, con
     * TRACKING = factor desde el turno startsAt. Sin la orden acierta el 7 %; con x2, el 24 % (dado fijo de 0,2).
     */
    private long supportHits(double factor, int startsAt) {
        ShipClass agile = shipClass(7L, "AGILE", 100, 50, 10, 50, 1000, 1.0);
        agile.setSpeed(100);
        agile.setManeuverability(2);
        Weapon gun = weapon(1L, "GUN", 10, 10, 1);
        gun.setProjectileSpeed(1);
        gun.setTrackingSpeed(1);
        gun.setTraverse(10);
        BattleStack a = stack(10L, attacker, ship, 4, 5);
        BattleStack d = stack(20L, defender, agile, 5, 5);
        BattleActiveModifier m = reveal(a, factor);
        m.setStat(ModifierStat.TRACKING);
        m.setStartsAtTurn(startsAt);
        TurnReport r = engine.resolve(state(1, List.of(a, d), factor == 1.0 ? List.of() : List.of(m)),
                CombatFixtures.catalog(List.of(slot(ship, 1, gun, 2))), new FixedRandom(0.2));
        return r.volleys().stream().filter(v -> v.shooterStackId() == 10L).mapToLong(v -> Math.round(v.hits())).sum();
    }

    @Test
    void cannonRevealOnlyAffectsCannons() {
        assertTrue(infoAfter(false, 1.5) > infoAfter(false, 1.0));
        assertEquals(infoAfter(true, 1.0), infoAfter(true, 1.5), 1e-9);   // los misiles no cambian
    }

    private double infoAfter(boolean missile, double factor) {
        ship.setSensors(20);                // sensores flojos: lo que se sabe del que dispara no se satura
        Weapon w = weapon(9L, "W", 10, 10, 1);
        w.setInterceptable(missile);
        w.setRevealGain(4);
        w.setRevealCap(60);
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);
        BattleActiveModifier m = reveal(a, factor);
        m.setStat(ModifierStat.CANNON_REVEAL);
        CombatState st = state(1, List.of(a, d), factor == 1.0 ? List.of() : List.of(m));
        st.visibilities().stream()
                .filter(v -> v.getObserverSide() == defender && v.getTargetStack() == a)
                .forEach(v -> v.setInfo(20));
        engine.resolve(st, catalog(List.of(slot(ship, 1, w, 2))), new FixedRandom());
        return st.visibilities().stream()
                .filter(v -> v.getObserverSide() == defender && v.getTargetStack() == a)
                .findFirst().orElseThrow().getInfo();
    }

    @Test
    void closeDetectionSpeedsUpTheInfoOnEnemiesInTheSameZoneOnly() {
        double normal = infoGainedOn(4, 1.0);
        double boosted = infoGainedOn(4, 2.0);
        assertTrue(boosted > normal);
        assertEquals(infoGainedOn(5, 1.0), infoGainedOn(5, 2.0), 1e-9);   // a 1 zona no cambia
    }

    /** Información del atacante sobre un enemigo en targetZone (20 al empezar), con CLOSE_DETECTION = factor. */
    private double infoGainedOn(int targetZone, double factor) {
        BattleStack a = stack(10L, attacker, ship, 4, 5);
        BattleStack d = stack(20L, defender, ship, targetZone, 5);
        BattleActiveModifier close = reveal(a, factor);
        close.setStat(ModifierStat.CLOSE_DETECTION);
        CombatState st = state(1, List.of(a, d), factor == 1.0 ? List.of() : List.of(close));
        st.visibilities().stream()
                .filter(v -> v.getObserverSide() == attacker && v.getTargetStack() == d)
                .forEach(v -> v.setInfo(20));
        engine.resolve(st, catalog(List.of()), new FixedRandom());
        return st.visibilities().stream()
                .filter(v -> v.getObserverSide() == attacker && v.getTargetStack() == d)
                .findFirst().orElseThrow().getInfo();
    }

    @Test
    void quickDefenseOnlyShootsAtTheNearestGroups() {
        assertEquals(20L, targetOf(1.0), "sin la orden elige el blanco blando, a 1 zona");
        assertEquals(21L, targetOf(2.0), "con la orden, el más cercano aunque sea peor blanco");
    }

    /** Blanco del atacante (zona 4) entre uno blando a 1 zona (20) y uno blindado en su zona (21). */
    private long targetOf(double nearest) {
        ShipClass soft = shipClass(6L, "SOFT", 100, 0, 0, 50, 1000, 1.0);
        ShipClass armored = shipClass(7L, "ARMORED", 100, 0, 90, 50, 1000, 1.0);
        Weapon gun = weapon(1L, "GUN", 10, 10, 1);
        BattleStack a = stack(10L, attacker, ship, 4, 5);
        BattleStack far = stack(20L, defender, soft, 5, 5);
        BattleStack near = stack(21L, defender, armored, 4, 5);
        BattleActiveModifier m = reveal(a, nearest);
        m.setStat(ModifierStat.NEAREST_TARGET);
        TurnReport r = engine.resolve(state(1, List.of(a, far, near), nearest == 1.0 ? List.of() : List.of(m)),
                catalog(List.of(slot(ship, 1, gun, 2))), new FixedRandom());
        return r.volleys().stream().filter(v -> v.shooterStackId() == 10L).findFirst().orElseThrow().targetStackId();
    }

    @Test
    void theHighPowerScanBoostsTheSensorsByDistance() {
        assertTrue(scannedInfo(4, ModifierStat.SENSORS_SAME_ZONE) > scannedInfo(4, null));
        assertEquals(scannedInfo(5, null), scannedInfo(5, ModifierStat.SENSORS_SAME_ZONE), 1e-9);   // solo en su zona
        assertTrue(scannedInfo(5, ModifierStat.SENSORS_NEXT_ZONE) > scannedInfo(5, null));
        assertTrue(scannedInfo(6, ModifierStat.SENSORS_FAR_ZONE) > scannedInfo(6, null));
    }

    /** Información del atacante (zona 4, sensores 30) sobre un enemigo en targetZone, con la potencia de scan ×1,5. */
    private double scannedInfo(int targetZone, ModifierStat scan) {
        ShipClass weakSensors = shipClass(8L, "WEAK", 100, 50, 10, 50, 30, 1.0);
        BattleStack a = stack(10L, attacker, weakSensors, 4, 5);
        BattleStack d = stack(20L, defender, ship, targetZone, 5);
        BattleActiveModifier m = reveal(a, 1.5);
        if (scan != null) {
            m.setStat(scan);
        }
        CombatState st = state(1, List.of(a, d), scan == null ? List.of() : List.of(m));
        engine.resolve(st, catalog(List.of()), new FixedRandom());
        return st.visibilities().stream()
                .filter(v -> v.getObserverSide() == attacker && v.getTargetStack() == d)
                .findFirst().orElseThrow().getInfo();
    }

    private CombatState state(int turn, List<BattleStack> stacks, List<BattleActiveModifier> modifiers) {
        return new CombatState(turn, 4, List.of(attacker, defender), stacks, knownTo(stacks), new ArrayList<>(),
                modifiers);
    }

    private BattleActiveModifier reveal(BattleStack stack, double amount) {
        BattleActiveModifier m = new BattleActiveModifier();
        m.setSide(stack.getSide());
        m.setStack(stack);
        m.setModifierSource(ModifierSource.ORDER);
        m.setSourceCode("TEST");
        m.setStat(ModifierStat.REVEAL);
        m.setOperation(ModifierOperation.MULTIPLY);
        m.setAmount(amount);
        m.setExpiresAtTurn(99);
        return m;
    }
}
