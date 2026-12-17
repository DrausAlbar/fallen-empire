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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.combat.CombatFixtures.FixedRandom;
import com.microgames.fallenempire.battle.entities.BattleActiveModifier;
import com.microgames.fallenempire.battle.entities.BattleEndReason;
import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ModifierOperation;
import com.microgames.fallenempire.battle.entities.ModifierSource;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.entities.Weapon;

/**
 * Escenarios base: dos grupos de la misma clase enfrentados en zonas contiguas (3 y 4).
 * Con el arma de CombatFixtures (precisión 2, sin límite de resolución ni seguimiento) la probabilidad de impacto es
 * 0,95 (el tope); la variación fija vale 1,0 y el dado fijo (0,5) hace que impacten todos los disparos.
 * Por eso una andanada de N disparos con daño D hace exactamente N x D de daño bruto. El dado fijo también hace que el
 * fuego disperso caiga siempre en la nave viva del medio de la lista.
 */
class CombatEngineTest {

    private final CombatEngine engine = new CombatEngine();

    private final BattleSide attacker = side(1L, SideRole.ATTACKER);
    private final BattleSide defender = side(2L, SideRole.DEFENDER);

    // casco 100, escudo 50, blindaje 10, firma 50, sensores 100, adquisición 1,0 (fija el objetivo en el mismo turno)
    private final ShipClass ship = shipClass(1L, "SHIP", 100, 50, 10, 50, 1000, 1.0);
    private final Weapon gun = weapon(1L, "GUN", 10, 10, 1);
    private final ShipClassWeapon gunSlot = slot(ship, 1, gun, 2);

    // ---------- Daño ----------

    @Test
    void shieldAbsorbsDamageBeforeTheHull() {
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);

        TurnReport r = engine.resolve(state(1, a, d), catalog(List.of(gunSlot)), new FixedRandom());

        // 10 impactos x 10 = 100 de daño bruto. El arma (penetración 10) siempre hace pasar el 4 % al casco.
        // Focalizado (2 paquetes de 20): el escudo de la nave en el punto de mira pierde 38,4 y el casco 1,6.
        // Disperso (6 impactos): la nave que los recibe agota su escudo (50) y pierde 10 de casco.
        assertEquals(2, r.volleys().size());
        assertEquals(100.0, r.volleys().get(0).damage(), 1e-9);
        assertEquals(250.0 - 38.4 - 50.0, d.getShieldPool(), 1e-9);
        assertEquals(500.0 - 100.0 + 38.4 + 50.0, d.getHullPool(), 1e-9);   // lo que no absorbe el escudo
        // El informe de la andanada contra d separa lo que quitó al escudo, al casco y lo que penetró: todo lo del
        // casco pasó a través del escudo (las naves aún tenían escudo al recibir cada impacto).
        TurnReport.VolleyReport onD = r.volleys().stream().filter(v -> v.targetStackId() == 20L).findFirst().orElseThrow();
        assertEquals(88.4, onD.shieldDamage(), 1e-9);
        assertEquals(11.6, onD.hullDamage(), 1e-9);
        assertEquals(11.6, onD.penetrated(), 1e-9);
        assertEquals(5, d.getShipCount());
        assertFalse(r.finished());
    }

    @Test
    void focusedFireLosesItsOverkillAndSpreadFireWearsDownTheGroup() {
        ShipClass bare = shipClass(5L, "BARE", 100, 0, 10, 50, 1000, 1.0);
        Weapon heavy = weapon(5L, "HEAVY", 30, 10, 1);
        BattleStack a = stack(10L, attacker, bare, 3, 5);
        BattleStack d = stack(20L, defender, bare, 4, 5);

        TurnReport r = engine.resolve(state(1, a, d), catalog(List.of(slot(bare, 1, heavy, 2))), new FixedRandom());

        // 10 impactos de 30. Focalizado (2 naves, paquetes de 60): el primero deja una nave a 40 y el segundo la
        // destruye (los 20 que sobran se pierden). Disperso (6 impactos de 30, uno a uno sobre una nave viva): la
        // primera nave que los recibe cae al cuarto (sobran 20) y la siguiente se queda a 40 con los otros dos.
        assertEquals(100.0 + 100.0 + 40.0, d.getHullPool(), 1e-9);
        assertEquals(3, d.getShipCount());
        TurnReport.StackLoss loss = r.losses().stream().filter(l -> l.stackId() == 20L).findFirst().orElseThrow();
        assertEquals(2, loss.shipsLost());
        // moral: perdió 260 de 500 de casco (52 %) -> 50 x 0,52 = 26
        assertEquals(74.0, defender.getMorale(), 1e-9);
    }

    @Test
    void armorReducesTheDamageThatPassesTheShields() {
        ShipClass armored = shipClass(6L, "ARMORED", 100, 0, 40, 50, 1000, 1.0);
        Weapon light = weapon(6L, "LIGHT", 10, 10, 1);       // penetración 10 contra blindaje 40 -> factor 0,25
        BattleStack a = stack(10L, attacker, armored, 3, 5);
        BattleStack d = stack(20L, defender, armored, 4, 5);

        engine.resolve(state(1, a, d), catalog(List.of(slot(armored, 1, light, 2))), new FixedRandom());

        // 100 de daño bruto x 0,25 = 25 sobre el casco
        assertEquals(500.0 - 25.0, d.getHullPool(), 1e-9);
    }

    @Test
    void damageModifierOfAGroupOnlyAffectsThatGroup() {
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);
        BattleActiveModifier doubleDamage = modifier(attacker, a, ModifierStat.DAMAGE, ModifierOperation.MULTIPLY, 2.0);

        engine.resolve(stateWith(1, List.of(a, d), List.of(doubleDamage)), catalog(List.of(gunSlot)), new FixedRandom());

        // el grupo bufado hace el doble (impactos de 20): los 2 paquetes de 40 vacían el escudo de una nave (50) y los
        // 6 impactos dispersos, el de otra. El enemigo hace el daño normal: 38,4 + 50 de escudo (el 4 % pasa al casco).
        assertEquals(250.0 - 50.0 - 50.0, d.getShieldPool(), 1e-9);
        assertEquals(250.0 - 88.4, a.getShieldPool(), 1e-9);     // el enemigo no
    }

    @Test
    void shieldsRegenerateAfterTheBattleUpToTheMaximum() {
        ship.setShieldRegen(4);
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);

        engine.resolve(state(1, a, d), catalog(List.of(gunSlot)), new FixedRandom());

        assertEquals(161.6 + 5 * 4, d.getShieldPool(), 1e-9);
    }

    @Test
    void aHitStrongerThanAShipsLifeDestroysItAtOnce() {
        ShipClass gunner = shipClass(7L, "GUNNER", 100, 0, 10, 50, 1000, 1.0);
        ShipClass target = shipClass(8L, "TARGET", 100, 0, 10, 50, 1000, 1.0);   // sin armas: no devuelve el fuego
        Weapon bomb = weapon(7L, "BOMB", 150, 10, 1);
        BattleStack a = stack(10L, attacker, gunner, 3, 4);                     // 4 naves x 1 montura
        BattleStack d = stack(20L, defender, target, 4, 10);

        engine.resolve(state(1, a, d), catalog(List.of(slot(gunner, 1, bomb, 1))), new FixedRandom());

        // cada impacto (focalizado o disperso) destruye una nave y sus 50 de sobra se pierden
        assertEquals(6, d.getShipCount());
        assertEquals(600.0, d.getHullPool(), 1e-9);
    }

    @Test
    void theSameSeedGivesTheSameDamage() {
        double[] first = spreadFireOutcome(42L);
        double[] second = spreadFireOutcome(42L);
        assertEquals(first[0], second[0], 1e-9);
        assertEquals(first[1], second[1], 1e-9);
        assertEquals(first[2], second[2], 1e-9);
    }

    /** 20 naves contra 20, con dados reales: devuelve naves, casco y escudo del defensor tras un turno. */
    private double[] spreadFireOutcome(long seed) {
        ShipClass gunner = shipClass(7L, "GUNNER", 100, 30, 10, 50, 1000, 1.0);
        ShipClass target = shipClass(8L, "TARGET", 40, 20, 5, 50, 1000, 1.0);
        Weapon gun = weapon(7L, "GUN2", 12, 15, 1);
        gun.setResolution(87);   // firma 50: acierta en torno al 60 % con información completa
        BattleSide att = side(1L, SideRole.ATTACKER);
        BattleSide def = side(2L, SideRole.DEFENDER);
        BattleStack a = stack(10L, att, gunner, 3, 20);
        BattleStack d = stack(20L, def, target, 4, 20);
        engine.resolve(new CombatState(1, 4, List.of(att, def), List.of(a, d), knownTo(List.of(a, d)), new ArrayList<>(), List.of()),
                catalog(List.of(slot(gunner, 1, gun, 4))), new java.util.Random(seed));
        return new double[] {d.getShipCount(), d.getHullPool(), d.getShieldPool()};
    }

    // ---------- Fin de batalla ----------

    @Test
    void theSideWithNoShipsLeftLosesByAnnihilation() {
        ShipClass bare = shipClass(5L, "BARE", 100, 0, 10, 50, 1000, 1.0);
        Weapon strong = weapon(5L, "STRONG", 100, 10, 1);
        BattleStack a = stack(10L, attacker, bare, 3, 10);
        BattleStack d = stack(20L, defender, bare, 4, 1);

        CombatState st = state(1, a, d);
        TurnReport r = engine.resolve(st, catalog(List.of(slot(bare, 1, strong, 2))), new FixedRandom());

        // atacante: 20 disparos x 0,95 x 100 = 1900 contra 100 de casco -> destruido
        // defensor: 2 disparos x 0,95 x 100 = 190 contra 1000 -> quedan 810 -> 9 naves
        assertEquals(List.of(20L), r.destroyedStackIds());
        assertEquals(1, st.destroyedStacks().size());
        assertEquals(9, a.getShipCount());
        assertEquals(BattleEndReason.ANNIHILATION, r.endReason());
        assertEquals(SideRole.ATTACKER, r.winner());
    }

    @Test
    void bothSidesWipedOutInTheSameTurnIsADraw() {
        ShipClass bare = shipClass(5L, "BARE", 100, 0, 10, 50, 1000, 1.0);
        Weapon strong = weapon(5L, "STRONG", 100, 10, 1);
        BattleStack a = stack(10L, attacker, bare, 3, 5);
        BattleStack d = stack(20L, defender, bare, 4, 5);

        TurnReport r = engine.resolve(state(1, a, d), catalog(List.of(slot(bare, 1, strong, 2))), new FixedRandom());

        assertEquals(BattleEndReason.ANNIHILATION, r.endReason());
        assertNull(r.winner());
    }

    @Test
    void aSideWithZeroMoraleLoses() {
        defender.setMorale(10);
        ShipClass bare = shipClass(5L, "BARE", 100, 0, 10, 50, 1000, 1.0);
        Weapon heavy = weapon(5L, "HEAVY", 30, 10, 1);
        BattleStack a = stack(10L, attacker, bare, 3, 5);
        BattleStack d = stack(20L, defender, bare, 4, 5);

        TurnReport r = engine.resolve(state(1, a, d), catalog(List.of(slot(bare, 1, heavy, 2))), new FixedRandom());

        assertEquals(0.0, defender.getMorale(), 1e-9);
        assertEquals(BattleEndReason.MORALE, r.endReason());
        assertEquals(SideRole.ATTACKER, r.winner());
    }

    @Test
    void atTheTurnLimitTheSideWithThreeToTwoHullWins() {
        ShipClass bare = shipClass(5L, "BARE", 100, 0, 10, 50, 1000, 1.0);
        Weapon blank = weapon(5L, "BLANK", 0, 10, 1);
        BattleStack a = stack(10L, attacker, bare, 0, 6);
        BattleStack d = stack(20L, defender, bare, 8, 4);

        TurnReport r = engine.resolve(state(BattleRules.MAX_TURNS, a, d), catalog(List.of(slot(bare, 1, blank, 2))),
                new FixedRandom());

        // 6000 de casco contra 4000: justo 3 a 2
        assertEquals(BattleEndReason.TURN_LIMIT, r.endReason());
        assertEquals(SideRole.ATTACKER, r.winner());
    }

    @Test
    void atTheTurnLimitWithoutThreeToTwoItIsADraw() {
        ShipClass bare = shipClass(5L, "BARE", 100, 0, 10, 50, 1000, 1.0);
        Weapon blank = weapon(5L, "BLANK", 0, 10, 1);
        BattleStack a = stack(10L, attacker, bare, 0, 5);
        BattleStack d = stack(20L, defender, bare, 8, 4);

        TurnReport r = engine.resolve(state(BattleRules.MAX_TURNS, a, d), catalog(List.of(slot(bare, 1, blank, 2))),
                new FixedRandom());

        assertEquals(BattleEndReason.TURN_LIMIT, r.endReason());
        assertNull(r.winner());
    }

    @Test
    void beforeTheTurnLimitTheBattleGoesOn() {
        ShipClass bare = shipClass(5L, "BARE", 100, 0, 10, 50, 1000, 1.0);
        Weapon blank = weapon(5L, "BLANK", 0, 10, 1);
        BattleStack a = stack(10L, attacker, bare, 0, 6);
        BattleStack d = stack(20L, defender, bare, 8, 1);

        TurnReport r = engine.resolve(state(BattleRules.MAX_TURNS - 1, a, d), catalog(List.of(slot(bare, 1, blank, 2))),
                new FixedRandom());

        assertNull(r.endReason());
    }

    // ---------- Adquisición, cooldown, alcance y visibilidad ----------

    @Test
    void aGroupNeedsSeveralTurnsToAcquireATargetWhenItsAcquisitionIsLow() {
        ShipClass slow = shipClass(7L, "SLOW", 100, 50, 10, 50, 1000, 0.5);
        BattleStack a = stack(10L, attacker, slow, 3, 5);
        BattleStack d = stack(20L, defender, slow, 4, 5);
        CombatCatalog cat = catalog(List.of(slot(slow, 1, gun, 2)));

        CombatState first = state(1, a, d);
        assertTrue(engine.resolve(first, cat, new FixedRandom()).volleys().isEmpty());   // progreso 0,5

        CombatState second = new CombatState(2, 4, List.of(attacker, defender), List.of(a, d),
                first.visibilities(), first.acquisitions(), List.of());
        assertEquals(2, engine.resolve(second, cat, new FixedRandom()).volleys().size());  // progreso 1,0
    }

    @Test
    void aWeaponWithCooldownSkipsTurns() {
        gun.setCooldownTurns(1);                                  // dispara cada 2 turnos
        BattleStack a = stack(10L, attacker, ship, 3, 100);
        BattleStack d = stack(20L, defender, ship, 4, 100);
        CombatCatalog cat = catalog(List.of(gunSlot));

        CombatState s1 = state(1, a, d);
        assertEquals(2, engine.resolve(s1, cat, new FixedRandom()).volleys().size());
        assertEquals(3, a.getSlot1ReadyAtTurn());

        CombatState s2 = next(2, s1, a, d);
        assertEquals(0, engine.resolve(s2, cat, new FixedRandom()).volleys().size());

        CombatState s3 = next(3, s2, a, d);
        assertEquals(2, engine.resolve(s3, cat, new FixedRandom()).volleys().size());
    }

    @Test
    void targetsOutOfWeaponRangeAreNeitherAcquiredNorShot() {
        Weapon shortRange = weapon(8L, "SHORT", 10, 10, 0);       // alcance: solo su propia zona
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);

        CombatState st = state(1, a, d);
        TurnReport r = engine.resolve(st, catalog(List.of(slot(ship, 1, shortRange, 2))), new FixedRandom());

        assertTrue(r.volleys().isEmpty());
        assertTrue(st.acquisitions().isEmpty());
    }

    @Test
    void aWeaponThatNeedsIdentificationCannotShootAtATargetOnlySeenAsAPosition() {
        // información 40 y sensores flojos (baja a unos 36 este turno): posición fijada, sin identificar
        ship.setSensors(20);
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);
        assertTrue(engine.resolve(positionOnly(a, d), catalog(List.of(gunSlot)), new FixedRandom()).volleys().isEmpty());

        gun.setMinVisibility(1);                                  // un arma que solo necesita la posición sí dispara
        gun.setLockThreshold(0.5);   // con info 36 la fijación avanza 0,67 por turno: un umbral bajo dispara ya
        BattleStack a2 = stack(11L, attacker, ship, 3, 5);
        BattleStack d2 = stack(21L, defender, ship, 4, 5);
        assertEquals(2, engine.resolve(positionOnly(a2, d2), catalog(List.of(gunSlot)), new FixedRandom()).volleys().size());
    }

    private CombatState positionOnly(BattleStack... stacks) {
        return new CombatState(1, 4, List.of(attacker, defender), List.of(stacks), knownTo(List.of(stacks), 40),
                new ArrayList<>(), List.of());
    }

    @Test
    void aGroupInTransitDoesNotFire() {
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        a.setStatus(StackStatus.IN_TRANSIT);
        BattleStack d = stack(20L, defender, ship, 4, 5);

        TurnReport r = engine.resolve(state(1, a, d), catalog(List.of(gunSlot)), new FixedRandom());

        assertTrue(r.volleys().stream().noneMatch(v -> v.shooterStackId() == 10L));
        assertTrue(r.volleys().stream().anyMatch(v -> v.shooterStackId() == 20L));   // el otro sí le dispara
    }

    @Test
    void anAdvancingGroupKeepsFiringWhileItMoves() {
        com.microgames.fallenempire.battle.entities.OrderType advance =
                new com.microgames.fallenempire.battle.entities.OrderType();
        advance.setCode("ADVANCE");
        advance.setMovementMode(com.microgames.fallenempire.battle.entities.MovementMode.ADVANCE);
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        // Avance en curso: ida hacia la zona 4, que dura 2 turnos (como lo deja StackManeuvers.startMission)
        a.setMissionOrder(advance);
        a.setMissionPhase(com.microgames.fallenempire.battle.entities.MissionPhase.OUTBOUND);
        a.setStatus(StackStatus.ON_MISSION);
        a.setOriginZone(3);
        a.setDestinationZone(4);
        a.setMissionTravelTurns(2);
        a.setArrivesAtTurn(3);
        BattleStack d = stack(20L, defender, ship, 4, 5);

        TurnReport r = engine.resolve(state(1, a, d), catalog(List.of(gunSlot)), new FixedRandom());

        assertTrue(r.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L));
    }

    @Test
    void aControlledRetreatFiresButAWithdrawalDoesNot() {
        BattleStack a = stack(10L, attacker, ship, 4, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);
        // Repliegue controlado de la 4 a la 3 (en misión, sin orden de misión): sigue combatiendo
        com.microgames.fallenempire.battle.maneuvers.StackManeuvers.retreat(a, 3, 1, geometryOneTurn());
        assertEquals(StackStatus.ON_MISSION, a.getStatus());
        TurnReport fighting = engine.resolve(state(1, a, d), catalog(List.of(gunSlot)), new FixedRandom());
        assertTrue(fighting.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L));

        // Retirada (en tránsito): no dispara
        BattleStack b = stack(11L, attacker, ship, 4, 5);
        b.setStatus(StackStatus.IN_TRANSIT);
        b.setMissionPhase(com.microgames.fallenempire.battle.entities.MissionPhase.RETURNING);
        b.setOriginZone(3);
        b.setArrivesAtTurn(3);
        BattleStack e = stack(21L, defender, ship, 4, 5);
        TurnReport withdrawing = engine.resolve(state(1, b, e), catalog(List.of(gunSlot)), new FixedRandom());
        assertTrue(withdrawing.volleys().stream().noneMatch(v -> v.shooterStackId() == 11L));
    }

    private static com.microgames.fallenempire.battle.maneuvers.ZoneGeometry geometryOneTurn() {
        return com.microgames.fallenempire.battle.maneuvers.ZoneGeometry.of(0, 1, 1, 1, 1, 1, 1, 1, 1);
    }

    @Test
    void firingRevealsTheShooterUpToTheWeaponCap() {
        double quiet = defenderInfoAboutTheShooterAfterFiring(0, 0);
        assertEquals(quiet + 7, defenderInfoAboutTheShooterAfterFiring(7, 100), 1e-9);   // suma su delación
        assertEquals(quiet + 4, defenderInfoAboutTheShooterAfterFiring(50, quiet + 4), 1e-9);   // hasta su tope
        assertEquals(quiet, defenderInfoAboutTheShooterAfterFiring(50, quiet - 1), 1e-9);   // si ya sabía más, nada
    }

    /** Información del defensor sobre el atacante tras un turno en que el atacante dispara su arma. */
    private double defenderInfoAboutTheShooterAfterFiring(double gain, double cap) {
        ship.setSensors(20);                // sensores flojos: lo que se sabe del que dispara no se satura
        Weapon w = weapon(9L, "REVEAL", 10, 10, 1);
        w.setRevealGain(gain);
        w.setRevealCap(cap);
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);
        CombatState st = state(1, a, d);
        st.visibilities().stream()          // el defensor apenas conocía al atacante
                .filter(v -> v.getObserverSide() == defender && v.getTargetStack() == a)
                .forEach(v -> v.setInfo(20));

        TurnReport r = engine.resolve(st, catalog(List.of(slot(ship, 1, w, 2))), new FixedRandom());

        assertTrue(r.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L));
        return st.visibilities().stream()
                .filter(v -> v.getObserverSide() == defender && v.getTargetStack() == a)
                .findFirst().orElseThrow().getInfo();
    }

    // ---------- Intercepción ----------

    @Test
    void aDestroyerCoversItsZoneAndTheNextOneAheadButNotThoseBehind() {
        ShipClass launcher = shipClass(2L, "LAUNCHER", 100, 0, 10, 50, 1000, 1.0);
        Weapon missile = weapon(2L, "MISSILE", 10, 10, 2);
        missile.setInterceptable(true);
        ShipClass escort = shipClass(3L, "ESCORT", 100, 0, 200, 50, 1000, 1.0);   // blindado: no es buen blanco
        Weapon antiAir = weapon(3L, "AA", 1, 1, 0);
        antiAir.setInterceptCapacity(1);
        ShipClass bare = shipClass(4L, "BARE", 100, 0, 0, 50, 1000, 1.0);
        CombatCatalog cat = catalog(List.of(slot(launcher, 1, missile, 2), slot(escort, 1, antiAir, 4)));

        // el defensor avanza bajando el índice: con el destructor en la 5, la 4 es la zona siguiente hacia el enemigo
        assertEquals(4, interceptedBy(cat, launcher, escort, bare, 5, 4));   // 1 zona por delante: cubierta (75 %)
        assertEquals(4, interceptedBy(cat, launcher, escort, bare, 4, 4));   // su propia zona: cubierta (60 %)
        assertEquals(0, interceptedBy(cat, launcher, escort, bare, 6, 4));   // 2 zonas por delante: fuera de su alcance
        assertEquals(0, interceptedBy(cat, launcher, escort, bare, 4, 5));   // detrás de él: ya no la cubre
    }

    /** Misiles que intercepta un destructor en guardZone contra 4 misiles lanzados desde la zona 4 a un blanco. */
    private long interceptedBy(CombatCatalog cat, ShipClass launcher, ShipClass escort, ShipClass bare,
                               int guardZone, int targetZone) {
        BattleStack a = stack(10L, attacker, launcher, 4, 2);
        BattleStack guard = stack(20L, defender, escort, guardZone, 1);
        BattleStack target = stack(21L, defender, bare, targetZone, 1);
        TurnReport r = engine.resolve(state(1, a, guard, target), cat, new FixedRandom(0.3));
        TurnReport.VolleyReport v = r.volleys().stream().filter(x -> x.shooterStackId() == 10L).findFirst().orElseThrow();
        assertEquals(21L, v.targetStackId());
        return v.intercepted();
    }

    @Test
    void eachInterceptionAttemptTakesAnAntiAirWeaponOutOfTheFight() {
        ShipClass launcher = shipClass(2L, "LAUNCHER", 100, 0, 10, 50, 1000, 1.0);
        Weapon missile = weapon(2L, "MISSILE", 10, 10, 2);
        missile.setInterceptable(true);
        ShipClass escort = shipClass(3L, "ESCORT", 100, 0, 200, 50, 1000, 1.0);
        Weapon antiAir = weapon(3L, "AA", 1, 1, 0);
        antiAir.setInterceptCapacity(1);
        ShipClass bare = shipClass(4L, "BARE", 100, 0, 0, 50, 1000, 1.0);
        CombatCatalog cat = catalog(List.of(slot(launcher, 1, missile, 2), slot(escort, 1, antiAir, 4)));

        // 1 lanzador: 2 misiles, 2 intentos; de las 4 armas antiaéreas disparan 2 (contra el lanzador)
        TurnReport r = engine.resolve(state(1, stack(10L, attacker, launcher, 4, 1), stack(20L, defender, escort, 4, 1),
                stack(21L, defender, bare, 4, 1)), cat, new FixedRandom());
        TurnReport.VolleyReport aa = r.volleys().stream().filter(x -> x.shooterStackId() == 20L).findFirst().orElseThrow();
        assertEquals(2, aa.shots());

        // 2 lanzadores: 4 misiles, 4 intentos; no le queda ninguna arma antiaérea para disparar
        TurnReport r2 = engine.resolve(state(1, stack(11L, attacker, launcher, 4, 2), stack(22L, defender, escort, 4, 1),
                stack(23L, defender, bare, 4, 1)), cat, new FixedRandom());
        assertTrue(r2.volleys().stream().noneMatch(x -> x.shooterStackId() == 22L));
    }

    @Test
    void aMissileThatIsNotStoppedAlwaysHits() {
        ShipClass launcher = shipClass(2L, "LAUNCHER", 100, 0, 10, 50, 1000, 1.0);
        Weapon missile = weapon(2L, "MISSILE", 10, 10, 2);
        missile.setInterceptable(true);
        missile.setResolution(1000);                    // un cañón con esta resolución fallaría siempre con el dado de 0,5
        ShipClass target = shipClass(4L, "TARGET", 100, 0, 0, 50, 1000, 1.0);
        CombatCatalog cat = catalog(List.of(slot(launcher, 1, missile, 2)));

        TurnReport r = engine.resolve(state(1, stack(10L, attacker, launcher, 3, 2), stack(20L, defender, target, 4, 1)),
                cat, new FixedRandom(0.99));
        assertEquals(4, r.volleys().get(0).hits(), 1e-9);
    }

    @Test
    void aShipDodgesMissilesMoreEasilyTheFurtherAwayTheyAreLaunched() {
        ShipClass launcher = shipClass(2L, "LAUNCHER", 100, 0, 10, 50, 1000, 1.0);
        Weapon missile = weapon(2L, "MISSILE", 10, 10, 2);
        missile.setInterceptable(true);
        ShipClass fighter = shipClass(4L, "FIGHTER", 100, 0, 0, 50, 1000, 1.0);
        fighter.setMissileDefense(0.6);
        CombatCatalog cat = catalog(List.of(slot(launcher, 1, missile, 2)));

        // desde la misma zona esquiva el 40 % (el dado fijo de 0,5 no basta): impactan los 4 misiles
        TurnReport close = engine.resolve(state(1, stack(10L, attacker, launcher, 4, 2),
                stack(20L, defender, fighter, 4, 1)), cat, new FixedRandom());
        assertEquals(0, close.volleys().get(0).intercepted());
        assertEquals(4, close.volleys().get(0).hits(), 1e-9);

        // desde 2 zonas esquiva el 60 %: los esquiva todos
        TurnReport far = engine.resolve(state(1, stack(11L, attacker, launcher, 2, 2),
                stack(21L, defender, fighter, 4, 1)), cat, new FixedRandom());
        assertEquals(4, far.volleys().get(0).intercepted());
        assertEquals(0, far.volleys().get(0).hits(), 1e-9);
    }

    @Test
    void antiAirCapacityInTheTargetZoneCancelsInterceptableShots() {
        ShipClass attackerClass = shipClass(2L, "ATT", 100, 0, 10, 50, 1000, 1.0);
        Weapon missile = weapon(2L, "MISSILE", 10, 10, 1);
        missile.setInterceptable(true);
        ShipClass defenderClass = shipClass(3L, "DEF", 100, 0, 10, 50, 1000, 1.0);
        Weapon antiAir = weapon(3L, "AA", 1, 1, 1);
        antiAir.setInterceptCapacity(1);

        BattleStack a = stack(10L, attacker, attackerClass, 3, 5);       // 5 naves x 2 montajes = 10 misiles
        BattleStack d = stack(20L, defender, defenderClass, 4, 1);       // 1 nave x 4 montajes = intercepta 4
        CombatCatalog cat = catalog(List.of(slot(attackerClass, 1, missile, 2), slot(defenderClass, 1, antiAir, 4)));

        TurnReport r = engine.resolve(state(1, a, d), cat, new FixedRandom(0.3));

        TurnReport.VolleyReport volley = r.volleys().stream()
                .filter(v -> v.shooterStackId() == 10L).findFirst().orElseThrow();
        assertEquals(10, volley.shots());
        assertEquals(4, volley.intercepted());
        assertEquals(6, volley.hits(), 1e-9);
    }

    // ---------- Recursos del bando ----------

    @Test
    void commandPointsAreGrantedEveryStrategyRound() {
        BattleStack a = stack(10L, attacker, ship, 3, 100);
        BattleStack d = stack(20L, defender, ship, 4, 100);
        CombatCatalog cat = catalog(List.of(gunSlot));

        CombatState s3 = state(3, a, d);
        engine.resolve(s3, cat, new FixedRandom());
        assertEquals(0, attacker.getCommandPoints());

        engine.resolve(next(4, s3, a, d), cat, new FixedRandom());
        assertEquals(1, attacker.getCommandPoints());
        assertEquals(1, defender.getCommandPoints());
    }

    // ---------- Ayudas ----------

    private CombatState state(int turn, BattleStack... stacks) {
        return stateWith(turn, List.of(stacks), List.of());
    }

    private CombatState stateWith(int turn, List<BattleStack> stacks, List<BattleActiveModifier> modifiers) {
        return new CombatState(turn, 4, List.of(attacker, defender), stacks, knownTo(stacks), new ArrayList<>(),
                modifiers);
    }

    /** Siguiente turno reutilizando las filas de visibilidad y adquisición del anterior. */
    private CombatState next(int turn, CombatState previous, BattleStack... stacks) {
        return new CombatState(turn, 4, List.of(attacker, defender), List.of(stacks),
                previous.visibilities(), previous.acquisitions(), List.of());
    }

    private static BattleActiveModifier modifier(BattleSide side, BattleStack stack, ModifierStat stat,
                                                 ModifierOperation operation, double amount) {
        BattleActiveModifier m = new BattleActiveModifier();
        m.setSide(side);
        m.setStack(stack);
        m.setModifierSource(ModifierSource.ORDER);
        m.setSourceCode("TEST");
        m.setStat(stat);
        m.setOperation(operation);
        m.setAmount(amount);
        m.setExpiresAtTurn(99);
        return m;
    }
}
