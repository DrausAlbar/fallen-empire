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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.combat.CombatFixtures.FixedRandom;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;

/** Paso 3-5 del rediseño: posición durante el viaje, fijación por arma, elección de blanco e incursión. */
class CombatTargetingTest {

    private final CombatEngine engine = new CombatEngine();
    private final BattleSide attacker = side(1L, SideRole.ATTACKER);
    private final BattleSide defender = side(2L, SideRole.DEFENDER);

    // casco 100, escudo 0, blindaje 10, firma 50, sensores 100, adquisición 1,0
    private final ShipClass ship = shipClass(1L, "SHIP", 100, 0, 10, 50, 1000, 1.0);

    // ---------- Posición durante el viaje y fuego de paso ----------

    @Test
    void aTravellingGroupAdvancesThroughTheZonesProportionally() {
        BattleStack s = travelling(10L, attacker, 2, 6, 4, 10);   // sale de 2 hacia 6, llega en el turno 10
        assertEquals(2, StackManeuvers.zoneAt(s, 6));             // turno de salida
        assertEquals(3, StackManeuvers.zoneAt(s, 7));
        assertEquals(4, StackManeuvers.zoneAt(s, 8));
        assertEquals(5, StackManeuvers.zoneAt(s, 9));
        assertEquals(6, StackManeuvers.zoneAt(s, 10));

        BattleStack back = travelling(11L, defender, 6, 2, 4, 10); // hacia atrás: trunca hacia el origen
        assertEquals(5, StackManeuvers.zoneAt(back, 7));

        BattleStack still = stack(12L, attacker, ship, 3, 5);      // sin misión: su zona
        assertEquals(3, StackManeuvers.zoneAt(still, 7));
    }

    @Test
    void enemiesShootAtAGroupThatCrossesTheirZone() {
        Weapon pointBlank = weapon(1L, "PB", 10, 10, 0);           // solo dispara en su propia zona
        CombatCatalog cat = catalog(List.of(slot(ship, 1, pointBlank, 2)));
        BattleStack guard = stack(20L, defender, ship, 4, 5);

        // A mitad de viaje (turno 8) el grupo que va de 2 a 6 cruza la zona 4: recibe fuego de paso
        BattleStack runner = travelling(10L, attacker, 2, 6, 4, 10);
        TurnReport crossing = engine.resolve(state(8, runner, guard), cat, new FixedRandom());
        assertTrue(crossing.volleys().stream().anyMatch(v -> v.shooterStackId() == 20L && v.targetStackId() == 10L));

        // Al salir (turno 6) sigue en la zona 2: fuera del alcance
        BattleStack leaving = travelling(11L, attacker, 2, 6, 4, 10);
        TurnReport start = engine.resolve(state(6, leaving, stack(21L, defender, ship, 4, 5)), cat, new FixedRandom());
        assertTrue(start.volleys().isEmpty());
    }

    // ---------- Umbral de fijación ----------

    @Test
    void lightWeaponsLockFasterThanHeavyOnes() {
        ShipClass slow = shipClass(2L, "SLOW", 100, 0, 10, 50, 1000, 0.4);   // fija 0,4 por turno
        Weapon light = weapon(2L, "LIGHT", 5, 10, 1);
        light.setLockThreshold(0.3);
        Weapon heavy = weapon(3L, "HEAVY", 50, 10, 1);
        heavy.setLockThreshold(1.0);
        CombatCatalog cat = catalog(List.of(slot(slow, 1, light, 1), slot(slow, 2, heavy, 1)));
        BattleStack a = stack(10L, attacker, slow, 3, 5);
        BattleStack d = stack(20L, defender, slow, 4, 5);

        TurnReport r = engine.resolve(state(1, a, d), cat, new FixedRandom());

        List<String> fromA = r.volleys().stream().filter(v -> v.shooterStackId() == 10L)
                .map(TurnReport.VolleyReport::weaponCode).toList();
        assertEquals(List.of("LIGHT"), fromA);
    }

    // ---------- Elección de blanco ----------

    @Test
    void lightWeaponsPickSmallTargetsAndHeavyWeaponsPickBigOnes() {
        ShipClass fighter = shipClass(3L, "FIGHTER", 20, 0, 5, 10, 1000, 1.0);
        fighter.setSpeed(100);
        fighter.setManeuverability(3);   // agilidad 3
        ShipClass hulk = shipClass(4L, "HULK", 800, 0, 80, 100, 1000, 1.0);
        Weapon autocannon = weapon(4L, "AUTO", 4, 4, 1);
        autocannon.setResolution(10);
        autocannon.setProjectileSpeed(10);
        autocannon.setTrackingSpeed(2);
        Weapon bigGun = weapon(5L, "BIG", 80, 120, 1);
        bigGun.setResolution(80);
        bigGun.setProjectileSpeed(2);
        bigGun.setTrackingSpeed(8);
        CombatCatalog cat = catalog(List.of(slot(ship, 1, autocannon, 1), slot(ship, 2, bigGun, 1)));

        BattleStack a = stack(10L, attacker, ship, 3, 1);
        BattleStack small = stack(20L, defender, fighter, 4, 5);
        BattleStack big = stack(21L, defender, hulk, 4, 1);

        TurnReport r = engine.resolve(state(1, a, small, big), cat, new FixedRandom());

        assertEquals(20L, targetOf(r, 10L, "AUTO"));
        assertEquals(21L, targetOf(r, 10L, "BIG"));
    }

    @Test
    void aStrikeGroupShootsItsTargetEvenIfAnotherIsMoreAttractive() {
        ShipClass bare = shipClass(5L, "BARE", 100, 0, 0, 50, 1000, 1.0);
        ShipClass armored = shipClass(6L, "ARMORED", 100, 0, 80, 50, 1000, 1.0);
        Weapon gun = weapon(6L, "GUN", 10, 5, 2);
        CombatCatalog cat = catalog(List.of(slot(ship, 1, gun, 2)));

        BattleStack raider = stack(10L, attacker, ship, 4, 3);
        BattleStack easy = stack(20L, defender, bare, 4, 3);       // sin blindaje: el blanco "natural"
        BattleStack prize = stack(21L, defender, armored, 5, 1);   // detrás y blindado: el objetivo de la incursión

        TurnReport normal = engine.resolve(state(1, raider, easy, prize), cat, new FixedRandom());
        assertEquals(20L, targetOf(normal, 10L, "GUN"));

        BattleStack striker = stack(11L, attacker, ship, 4, 3);
        striker.setMissionTargetId(21L);
        TurnReport strike = engine.resolve(state(1, striker, stack(22L, defender, bare, 4, 3),
                stack(21L, defender, armored, 5, 1)), cat, new FixedRandom());
        assertEquals(21L, targetOf(strike, 11L, "GUN"));
    }

    @Test
    void eachWeaponPicksItsBestTargetWithoutLookingAtTheOthers() {
        ShipClass bare = shipClass(5L, "BARE", 100, 0, 0, 50, 1000, 1.0);
        ShipClass armored = shipClass(6L, "ARMORED", 100, 0, 20, 50, 1000, 1.0);   // blindaje 20: factor 0,5
        Weapon gun = weapon(6L, "GUN", 10, 10, 2);
        CombatCatalog cat = catalog(List.of(slot(ship, 1, gun, 2)));

        // cada grupo hace ~95 de daño esperado. El grupo sin blindaje es el mejor blanco para todos: ya no se reparte el
        // fuego según lo que disparan los demás (el daño de sobra se pierde en el fuego concentrado y el disperso).
        TurnReport r = engine.resolve(state(1,
                stack(10L, attacker, ship, 4, 5), stack(11L, attacker, ship, 4, 5), stack(12L, attacker, ship, 4, 5),
                stack(20L, defender, bare, 4, 1), stack(21L, defender, armored, 4, 5)), cat, new FixedRandom());

        assertEquals(20L, targetOf(r, 10L, "GUN"));
        assertEquals(20L, targetOf(r, 11L, "GUN"));
        assertEquals(20L, targetOf(r, 12L, "GUN"));
    }

    @Test
    void aStrikeGroupThatLostItsTargetShootsAnotherGroupInTheMissionZone() {
        ShipClass bare = shipClass(5L, "BARE", 100, 0, 0, 50, 1000, 1.0);
        ShipClass armored = shipClass(6L, "ARMORED", 100, 0, 80, 50, 1000, 1.0);
        Weapon gun = weapon(6L, "GUN", 10, 5, 2);
        CombatCatalog cat = catalog(List.of(slot(ship, 1, gun, 2)));

        // el objetivo (99) ya no existe; en la zona de la misión (5) queda un grupo blindado y en la 4, uno sin blindaje
        BattleStack striker = stack(11L, attacker, ship, 4, 3);
        striker.setMissionTargetId(99L);
        striker.setDestinationZone(5);
        TurnReport r = engine.resolve(state(1, striker, stack(22L, defender, bare, 4, 3),
                stack(21L, defender, armored, 5, 1)), cat, new FixedRandom());
        assertEquals(21L, targetOf(r, 11L, "GUN"));
    }

    // ---------- Esquive y alcance ----------

    @Test
    void aSlowHeavyGunHitsAnAgileTargetBestAtItsIdealDistance() {
        ShipClass agile = shipClass(9L, "AGILE", 100, 0, 10, 50, 1000, 1.0);
        agile.setSpeed(100);
        agile.setManeuverability(2);                       // a crucero (75), evasión 1,5
        Weapon gun = weapon(7L, "HEAVY", 10, 10, 4);       // alcance 4 zonas (1700 u)
        gun.setProjectileSpeed(16);                        // distancia ideal √(16 / 1) - 1 = 3 pasos (1000 u)
        gun.setTrackingSpeed(1);
        CombatCatalog cat = catalog(List.of(slot(ship, 1, gun, 2)));

        // Misma zona: el blanco cruza el visor más rápido de lo que la montura lo sigue (0,99 x 0,31 x 1,2 = 0,37).
        TurnReport near = engine.resolve(state(1, stack(10L, attacker, ship, 4, 5), stack(20L, defender, agile, 4, 5)),
                cat, new FixedRandom(0.5));
        assertEquals(0, volleyOf(near, 10L).hits(), 1e-9);

        // A 3 zonas (1050 u, 3,15 pasos): 0,87 x 0,89 x 1,2 = 0,92; con el dado de 0,5 impactan los 10 disparos.
        TurnReport ideal = engine.resolve(state(1, stack(11L, attacker, ship, 4, 5), stack(21L, defender, agile, 7, 5)),
                cat, new FixedRandom(0.5));
        assertEquals(10, volleyOf(ideal, 11L).hits(), 1e-9);
    }

    @Test
    void aWeaponDoesNotFireBeyondItsMaximumRange() {
        Weapon autocannon = weapon(7L, "AUTO", 10, 10, 1);
        CombatCatalog cat = catalog(List.of(slot(ship, 1, autocannon, 2)));
        TurnReport next = engine.resolve(state(1, stack(11L, attacker, ship, 3, 5), stack(21L, defender, ship, 4, 5)),
                cat, new FixedRandom());
        assertEquals(10, volleyOf(next, 11L).hits(), 1e-9);
        TurnReport far = engine.resolve(state(1, stack(12L, attacker, ship, 2, 5), stack(22L, defender, ship, 4, 5)),
                cat, new FixedRandom());
        assertTrue(far.volleys().stream().noneMatch(v -> v.shooterStackId() == 12L));
    }

    // ---------- Escudo y penetración ----------

    @Test
    void penetratingWeaponsHitTheHullOfSmallShipsThroughTheirShield() {
        ShipClass fighter = shipClass(8L, "FIGHTER", 20, 10, 0, 50, 1000, 1.0);   // escudo 10 por nave, sin blindaje
        Weapon cannon = weapon(8L, "CANNON", 8, 25, 1);                          // penetración 25 > dureza 10: el 80 % entero al escudo
        BattleStack a = stack(10L, attacker, ship, 3, 1);                        // 1 nave, 1 montura: 1 impacto
        BattleStack d = stack(20L, defender, fighter, 4, 5);

        engine.resolve(state(1, a, d), catalog(List.of(slot(ship, 1, cannon, 1))), new FixedRandom());

        // un impacto de 8 sobre un caza con 10 de escudo: 6,4 al escudo y el 20 % (1,6) al casco
        assertEquals(50.0 - 6.4, d.getShieldPool(), 1e-9);
        assertEquals(100.0 - 1.6, d.getHullPool(), 1e-9);
    }

    @Test
    void weakWeaponsBarelyGetThroughTheShield() {
        ShipClass fighter = shipClass(8L, "FIGHTER", 20, 10, 0, 50, 1000, 1.0);
        Weapon autocannon = weapon(9L, "AUTO", 8, 4, 1);                          // penetración 4 contra dureza 10: el escudo frena el 60 %
        BattleStack a = stack(10L, attacker, ship, 3, 1);
        BattleStack d = stack(20L, defender, fighter, 4, 5);

        engine.resolve(state(1, a, d), catalog(List.of(slot(ship, 1, autocannon, 1))), new FixedRandom());

        // el mismo impacto de 8: al escudo 6,4 × 0,4 = 2,56; el 20 % (1,6) pasa igual al casco
        assertEquals(50.0 - 2.56, d.getShieldPool(), 1e-9);
        assertEquals(100.0 - 1.6, d.getHullPool(), 1e-9);
    }

    @Test
    void aPenetratingWeaponCanDownSmallShipsBeforeTheirShieldIsGone() {
        ShipClass fighter = shipClass(8L, "FIGHTER", 20, 10, 0, 50, 1000, 1.0);
        Weapon cannon = weapon(8L, "CANNON", 10, 25, 1);
        BattleStack a = stack(10L, attacker, ship, 3, 5);                        // 5 naves x 2 monturas = 10 impactos
        BattleStack d = stack(20L, defender, fighter, 4, 5);

        engine.resolve(state(1, a, d), catalog(List.of(slot(ship, 1, cannon, 2))), new FixedRandom());

        // Focalizado (1 nave, paquete de 20): agota los 10 de escudo de un caza y le deja 10 de casco. Disperso (8
        // impactos de 10, con el dado fijo siempre en la nave del medio): cada caza cae al tercero (8 al escudo y 2 al
        // casco; luego 2 al escudo y 8 al casco; luego 10) y el último recibe 2, que le dejan sin escudo y con 10.
        assertEquals(3, d.getShipCount());
        assertEquals(10.0 + 10.0 + 20.0, d.getHullPool(), 1e-6);
        assertEquals(0.0 + 0.0 + 10.0, d.getShieldPool(), 1e-6);
    }

    // ---------- Prioridad de objetivo ----------

    @Test
    void aWeaponPrefersItsTargetSize() {
        ShipClass small = shipClass(9L, "SMALL", 100, 0, 10, 50, 1000, 1.0);
        small.setSize(ShipSize.SMALL);
        ShipClass large = shipClass(10L, "LARGE", 100, 0, 10, 50, 1000, 1.0);
        large.setSize(ShipSize.LARGE);
        Weapon gun = weapon(10L, "GUN", 10, 10, 1);
        CombatCatalog cat = catalog(List.of(slot(ship, 1, gun, 2)));

        // sin preferencia, empate: el de menor id
        TurnReport none = engine.resolve(state(1, stack(10L, attacker, ship, 3, 5),
                stack(20L, defender, small, 4, 5), stack(21L, defender, large, 4, 5)), cat, new FixedRandom());
        assertEquals(20L, targetOf(none, 10L, "GUN"));

        gun.setPreferredSize(ShipSize.LARGE);
        TurnReport pref = engine.resolve(state(1, stack(11L, attacker, ship, 3, 5),
                stack(22L, defender, small, 4, 5), stack(23L, defender, large, 4, 5)), cat, new FixedRandom());
        assertEquals(23L, targetOf(pref, 11L, "GUN"));
    }

    // ---------- Ayudas ----------

    private BattleStack travelling(long id, BattleSide side, int from, int to, int travel, int arrivesAt) {
        BattleStack s = stack(id, side, ship, from, 5);
        s.setOriginZone(to < from ? to : from);
        s.setDestinationZone(to);
        s.setMissionTravelTurns(travel);
        s.setArrivesAtTurn(arrivesAt);
        s.setMissionPhase(MissionPhase.OUTBOUND);
        s.setStatus(StackStatus.IN_TRANSIT);
        if (to < from) {   // la vuelta: zoneIndex es el destino de la ida, originZone hacia donde vuelve
            s.setMissionPhase(MissionPhase.RETURNING);
        }
        return s;
    }

    private static TurnReport.VolleyReport volleyOf(TurnReport r, long shooter) {
        return r.volleys().stream().filter(v -> v.shooterStackId() == shooter).findFirst().orElseThrow();
    }

    private static long targetOf(TurnReport r, long shooter, String weaponCode) {
        return r.volleys().stream()
                .filter(v -> v.shooterStackId() == shooter && v.weaponCode().equals(weaponCode))
                .findFirst().orElseThrow().targetStackId();
    }

    private CombatState state(int turn, BattleStack... stacks) {
        return new CombatState(turn, 4, List.of(attacker, defender), List.of(stacks), knownTo(List.of(stacks)),
                new ArrayList<>(), heldIntel(List.of(attacker, defender), List.of()));
    }
}
