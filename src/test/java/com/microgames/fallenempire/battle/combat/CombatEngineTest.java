package com.microgames.fallenempire.battle.combat;

import com.microgames.fallenempire.battle.rules.ZoneGeometry;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.missions.common.Retreat;
import com.microgames.fallenempire.battle.missions.common.FireControl;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.catalog;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.heldIntel;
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
import com.microgames.fallenempire.battle.entities.EmissionType;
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
import com.microgames.fallenempire.battle.core.ObjectiveRules;
import com.microgames.fallenempire.battle.mechanics.damage.ShieldRegeneration;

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
        ship.setShieldHardness(0);                     // sin dureza: el 80 % de cada impacto va entero al escudo
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);

        TurnReport r = engine.resolve(state(1, a, d), catalog(List.of(gunSlot)), new FixedRandom());

        // 10 impactos x 10 = 100 de daño bruto; de cada impacto, el 80 % al escudo y el 20 % al casco.
        // Focalizado (1 nave, paquete de 20): 16 al escudo y 4 al casco.
        // Disperso (8 impactos de 10 a la misma nave): 6 impactos le quitan 48 de escudo y 12 de casco; el 7.º agota
        // los 2 que quedan y lo que no cubren (6) pasa al casco con su 20 % (2); el 8.º, entero al casco (10).
        assertEquals(2, r.volleys().size());
        assertEquals(100.0, r.volleys().get(0).damage(), 1e-9);
        assertEquals(250.0 - 16.0 - 50.0, d.getShieldPool(), 1e-9);
        assertEquals(500.0 - 4.0 - 30.0, d.getHullPool(), 1e-9);
        // El informe separa escudo, casco y lo que llegó al casco con el escudo aún en pie (el 20 %).
        TurnReport.VolleyReport onD = r.volleys().stream().filter(v -> v.targetStackId() == 20L).findFirst().orElseThrow();
        assertEquals(66.0, onD.shieldDamage(), 1e-9);
        assertEquals(34.0, onD.hullDamage(), 1e-9);
        assertEquals(4.0 + 6 * 2.0 + 2.0, onD.penetrated(), 1e-9);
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
    }

    @Test
    void armorReducesTheDamageThatPassesTheShields() {
        ShipClass armored = shipClass(6L, "ARMORED", 100, 0, 40, 50, 1000, 1.0);
        Weapon light = weapon(6L, "LIGHT", 10, 10, 1);       // penetración 10 contra blindaje 40: 20 % + 80 % × 0,25 = 0,4
        BattleStack a = stack(10L, attacker, armored, 3, 5);
        BattleStack d = stack(20L, defender, armored, 4, 5);

        engine.resolve(state(1, a, d), catalog(List.of(slot(armored, 1, light, 2))), new FixedRandom());

        // 100 de daño bruto x 0,4 = 40 sobre el casco
        assertEquals(500.0 - 40.0, d.getHullPool(), 1e-9);
    }

    @Test
    void damageModifierOfAGroupOnlyAffectsThatGroup() {
        ship.setShieldHardness(0);
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);
        BattleActiveModifier doubleDamage = modifier(attacker, a, ModifierStat.DAMAGE, ModifierOperation.MULTIPLY, 2.0);

        engine.resolve(stateWith(1, List.of(a, d), List.of(doubleDamage)), catalog(List.of(gunSlot)), new FixedRandom());

        // el grupo bufado hace el doble (impactos de 20): el paquete de 40 quita 32 de escudo a una nave y los 8
        // impactos dispersos vacían el de otra. El enemigo hace el daño normal: 16 + 50 de escudo.
        assertEquals(250.0 - 32.0 - 50.0, d.getShieldPool(), 1e-9);
        assertEquals(250.0 - 66.0, a.getShieldPool(), 1e-9);     // el enemigo no
    }

    @Test
    void shieldsDoNotRegenerateInActiveCombatButDoAfterwardsUpToTheMaximum() {
        ship.setShieldRegen(4);
        ship.setShieldHardness(0);
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);

        engine.resolve(state(1, a, d), catalog(List.of(gunSlot)), new FixedRandom());
        assertEquals(184.0, d.getShieldPool(), 1e-9, "le acaban de disparar: no regenera");

        StatResolver stats = new StatResolver(List.of(), 1);
        ShieldRegeneration.regenerate(stats, d, 1 + ActiveCombat.ACTIVE_COMBAT_TICKS - 1);
        assertEquals(184.0, d.getShieldPool(), 1e-9, "sigue en combate activo");
        ShieldRegeneration.regenerate(stats, d, 1 + ActiveCombat.ACTIVE_COMBAT_TICKS);
        assertEquals(184.0 + 5 * 4, d.getShieldPool(), 1e-9);
        d.setShieldPool(249);
        ShieldRegeneration.regenerate(stats, d, 50);
        assertEquals(250.0, d.getShieldPool(), 1e-9, "como mucho el máximo");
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
        engine.resolve(new CombatState(1, 4, List.of(att, def), List.of(a, d), knownTo(List.of(a, d)), new ArrayList<>(),
                heldIntel(List.of(att, def), List.of())),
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

        // atacante: 20 disparos de 100 contra 100 de casco -> destruido
        // defensor: 2 disparos de 100 (sin dado de daño) contra 10 naves de 100 -> caen 2
        assertEquals(List.of(20L), r.destroyedStackIds());
        assertEquals(1, st.destroyedStacks().size());
        assertEquals(8, a.getShipCount());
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
    void theSideThatRunsOutOfMoraleLoses() {
        ShipClass bare = shipClass(5L, "BARE", 100, 0, 10, 50, 1000, 1.0);
        Weapon blank = weapon(5L, "BLANK", 0, 10, 1);
        BattleStack a = stack(10L, attacker, bare, 0, 5);
        BattleStack d = stack(20L, defender, bare, 8, 5);
        attacker.setObjectiveHeld(true);
        defender.setMorale(ObjectiveRules.MORALE_LOSS_PER_ROUND);   // la última ronda con el objetivo enemigo

        TurnReport r = engine.resolve(state(BattleRules.TICKS_PER_ROUND, a, d),
                catalog(List.of(slot(bare, 1, blank, 2))), new FixedRandom());

        assertEquals(BattleEndReason.MORALE, r.endReason());
        assertEquals(SideRole.ATTACKER, r.winner());
        assertEquals(SideRole.DEFENDER, r.objective().moraleLoser());
    }

    @Test
    void atTheTurnLimitTheSideWithThreeToTwoHullWins() {
        ShipClass bare = shipClass(5L, "BARE", 100, 0, 10, 50, 1000, 1.0);
        Weapon blank = weapon(5L, "BLANK", 0, 10, 1);
        BattleStack a = stack(10L, attacker, bare, 0, 6);
        BattleStack d = stack(20L, defender, bare, 8, 4);

        TurnReport r = engine.resolve(state(BattleRules.MAX_TICKS, a, d), catalog(List.of(slot(bare, 1, blank, 2))),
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

        TurnReport r = engine.resolve(state(BattleRules.MAX_TICKS, a, d), catalog(List.of(slot(bare, 1, blank, 2))),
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

        TurnReport r = engine.resolve(state(BattleRules.MAX_TICKS - 1, a, d), catalog(List.of(slot(bare, 1, blank, 2))),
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
        // inteligencia 70 y sensores lentos (apenas cambia este tick): Analizando, sin Escanear
        ship.setSensorFrequency(2);
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);
        assertTrue(engine.resolve(positionOnly(a, d), catalog(List.of(gunSlot)), new FixedRandom()).volleys().isEmpty());

        gun.setMinIntel(IntelLevel.ANALYZING.threshold());     // un arma que solo pide Analizando sí dispara
        gun.setLockThreshold(0.5);   // con un umbral bajo la fijación llega en el mismo tick
        BattleStack a2 = stack(11L, attacker, ship, 3, 5);
        BattleStack d2 = stack(21L, defender, ship, 4, 5);
        assertEquals(2, engine.resolve(positionOnly(a2, d2), catalog(List.of(gunSlot)), new FixedRandom()).volleys().size());
    }

    private CombatState positionOnly(BattleStack... stacks) {
        return new CombatState(1, 4, List.of(attacker, defender), List.of(stacks), knownTo(List.of(stacks), 70),
                new ArrayList<>(), List.of());
    }

    @Test
    void aGroupInTransitKeepsFiring() {
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        a.setStatus(StackStatus.IN_TRANSIT);
        BattleStack d = stack(20L, defender, ship, 4, 5);

        TurnReport r = engine.resolve(state(1, a, d), catalog(List.of(gunSlot)), new FixedRandom());

        assertTrue(r.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L), "de viaje también dispara");
        assertTrue(r.volleys().stream().anyMatch(v -> v.shooterStackId() == 20L));
    }

    @Test
    void anAdvancingGroupKeepsFiringWhileItMoves() {
        com.microgames.fallenempire.battle.entities.OrderType advance =
                new com.microgames.fallenempire.battle.entities.OrderType();
        advance.setCode("ADVANCE");
        advance.setMovementMode(com.microgames.fallenempire.battle.entities.MovementMode.ADVANCE);
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        // Avance en curso: ida hacia la zona 4, que dura 2 turnos (como lo deja MissionLifecycle.startMission)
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
        Retreat.retreat(a, 3, 1, geometryOneTurn());
        assertEquals(StackStatus.ON_MISSION, a.getStatus());
        TurnReport fighting = engine.resolve(state(1, a, d), catalog(List.of(gunSlot)), new FixedRandom());
        assertTrue(fighting.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L));

        // Retirada (en tránsito, sin orden): las armas quedan bloqueadas, solo defienden las bengalas (FireControl)
        BattleStack b = stack(11L, attacker, ship, 4, 5);
        b.setStatus(StackStatus.IN_TRANSIT);
        b.setMissionPhase(com.microgames.fallenempire.battle.entities.MissionPhase.RETURNING);
        b.setOriginZone(3);
        b.setArrivesAtTurn(3);
        BattleStack e = stack(21L, defender, ship, 4, 5);
        TurnReport withdrawing = engine.resolve(state(1, b, e), catalog(List.of(gunSlot)), new FixedRandom());
        assertTrue(withdrawing.volleys().stream().noneMatch(v -> v.shooterStackId() == 11L));
    }

    private static com.microgames.fallenempire.battle.rules.ZoneGeometry geometryOneTurn() {
        return com.microgames.fallenempire.battle.rules.ZoneGeometry.of(0, 1, 1, 1, 1, 1, 1, 1, 1);
    }

    @Test
    void firingEmitsAPulseThatTheEnemyPassiveHears() {
        double quiet = defenderInfoAboutTheShooterAfterFiring(0, EmissionType.THERMAL, 100, 0);
        double loud = defenderInfoAboutTheShooterAfterFiring(400, EmissionType.THERMAL, 100, 0);
        assertTrue(shots > 1);
        assertTrue(loud > quiet, "el pasivo térmico oye el disparo y la inteligencia salta");
        assertTrue(loud <= IntelFormulas.THERMAL_CEILING + 1e-9, "como mucho hasta el techo del canal");
        assertEquals(quiet, defenderInfoAboutTheShooterAfterFiring(400, EmissionType.THERMAL, 0, 100), 1e-9,
                "un disparo térmico no lo oye el oído electrónico");
        assertTrue(defenderInfoAboutTheShooterAfterFiring(400, EmissionType.ELECTRONIC, 0, 100) > quiet,
                "el guiado lo oye el oído electrónico");
    }

    /** Inteligencia del defensor sobre el atacante tras un tick en que el atacante dispara su arma. */
    /** Disparos del atacante en la última llamada (todas sus andanadas). */
    private long shots;

    private double defenderInfoAboutTheShooterAfterFiring(double emission, EmissionType type, double thermalSensitivity,
                                                          double electronicSensitivity) {
        ship.setSensorFrequency(2);         // sensores lentos: lo que se sabe del que dispara no se satura
        ship.setSensorThermalSensitivity(thermalSensitivity);
        ship.setSensorElectronicSensitivity(electronicSensitivity);
        Weapon w = weapon(9L, "REVEAL", 10, 10, 1);
        w.setEmission(emission);
        w.setEmissionType(type);
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);
        CombatState st = state(1, a, d);
        st.visibilities().stream()          // el defensor apenas conocía al atacante
                .filter(v -> v.getObserverSide() == defender && v.getTargetStack() == a)
                .forEach(v -> v.setIntel(20));

        TurnReport r = engine.resolve(st, catalog(List.of(slot(ship, 1, w, 2))), new FixedRandom());

        assertTrue(r.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L));
        shots = r.volleys().stream().filter(v -> v.shooterStackId() == 10L).mapToLong(TurnReport.VolleyReport::shots).sum();
        return st.visibilities().stream()
                .filter(v -> v.getObserverSide() == defender && v.getTargetStack() == a)
                .findFirst().orElseThrow().getIntel();
    }

    // ---------- Intercepción ----------

    @Test
    void anAntiAirCoversTheTargetsItsRangeReaches() {
        ShipClass launcher = shipClass(2L, "LAUNCHER", 100, 0, 10, 50, 1000, 1.0);
        Weapon missile = weapon(2L, "MISSILE", 10, 10, 2);
        missile.setInterceptable(true);
        ShipClass escort = shipClass(3L, "ESCORT", 100, 0, 200, 50, 1000, 1.0);   // blindado: no es buen blanco
        Weapon antiAir = weapon(3L, "AA", 1, 1, 0);
        antiAir.setInterceptCapacity(1);
        antiAir.setRangeUnits(450);                                                // de centro a centro, 1 zona
        ShipClass bare = shipClass(4L, "BARE", 100, 0, 0, 50, 1000, 1.0);
        CombatCatalog cat = catalog(List.of(slot(launcher, 1, missile, 2), slot(escort, 1, antiAir, 4)));

        // Centros: zona 4 a 1500, zona 5 a 1900, zona 6 a 2200. Cubre lo que su alcance alcanza, delante o detrás.
        assertEquals(4, interceptedBy(cat, launcher, escort, bare, 5, 4));   // a 400 u: cubierta
        assertEquals(4, interceptedBy(cat, launcher, escort, bare, 4, 4));   // en su posición: cubierta
        assertEquals(0, interceptedBy(cat, launcher, escort, bare, 6, 4));   // a 700 u: fuera de su alcance
        assertEquals(4, interceptedBy(cat, launcher, escort, bare, 4, 5));   // detrás, a 400 u: también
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
        antiAir.setRangeUnits(450);                                                // de centro a centro, 1 zona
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
    void flaresDivertMissilesMoreEasilyTheFurtherAwayTheyAreLaunched() {
        ShipClass launcher = shipClass(2L, "LAUNCHER", 100, 0, 10, 50, 1000, 1.0);
        Weapon missile = weapon(2L, "MISSILE", 10, 10, 2);
        missile.setInterceptable(true);
        ShipClass fighter = shipClass(4L, "FIGHTER", 100, 0, 0, 50, 1000, 1.0);
        Weapon flares = flares(9L, 0.6, 4);
        CombatCatalog cat = catalog(List.of(slot(launcher, 1, missile, 2), slot(fighter, 3, flares, 1)));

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
    void withoutFlaresLeftNothingDivertsTheMissiles() {
        ShipClass launcher = shipClass(2L, "LAUNCHER", 100, 0, 10, 50, 1000, 1.0);
        Weapon missile = weapon(2L, "MISSILE", 10, 10, 2);
        missile.setInterceptable(true);
        ShipClass fighter = shipClass(4L, "FIGHTER", 100, 0, 0, 50, 1000, 1.0);
        Weapon flares = flares(9L, 0.6, 1);   // 1 bengala por nave
        CombatCatalog cat = catalog(List.of(slot(launcher, 1, missile, 2), slot(fighter, 3, flares, 1)));
        BattleStack target = stack(21L, defender, fighter, 4, 1);   // a 2 zonas; 1 nave: 1 bengala en total

        TurnReport r = engine.resolve(state(1, stack(11L, attacker, launcher, 2, 2), target), cat, new FixedRandom());
        assertEquals(1, r.volleys().get(0).intercepted());   // la única bengala desvía el primero
        assertEquals(3, r.volleys().get(0).hits(), 1e-9);    // los otros 3 impactan
        assertEquals(0, target.magazine(3), 1e-9);
    }

    @Test
    void flaresNeverFireAtTargets() {
        Weapon flares = flares(9L, 0.6, 4);
        assertTrue(flares.isPassive());
    }

    private static Weapon flares(long id, double chance, int magazine) {
        Weapon w = weapon(id, "FLARES", 0, 0, 0);
        w.setSelfDefense(chance);
        w.setMagazineSize(magazine);
        w.setAmmoCapacity(0);
        return w;
    }

    @Test
    void antiAirCapacityInTheTargetZoneCancelsInterceptableShots() {
        ShipClass attackerClass = shipClass(2L, "ATT", 100, 0, 10, 50, 1000, 1.0);
        Weapon missile = weapon(2L, "MISSILE", 10, 10, 1);
        missile.setInterceptable(true);
        ShipClass defenderClass = shipClass(3L, "DEF", 100, 0, 10, 50, 1000, 1.0);
        Weapon antiAir = weapon(3L, "AA", 1, 1, 1);
        antiAir.setInterceptCapacity(1);
        antiAir.setRangeUnits(450);                                                // de centro a centro, 1 zona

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
                heldIntel(List.of(attacker, defender), modifiers));
    }

    /** Siguiente turno reutilizando las filas de visibilidad y adquisición del anterior. */
    private CombatState next(int turn, CombatState previous, BattleStack... stacks) {
        return new CombatState(turn, 4, List.of(attacker, defender), List.of(stacks),
                previous.visibilities(), previous.acquisitions(), heldIntel(List.of(attacker, defender), List.of()));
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
