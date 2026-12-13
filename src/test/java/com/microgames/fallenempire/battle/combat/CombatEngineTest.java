package com.microgames.fallenempire.battle.combat;

import static com.microgames.fallenempire.battle.combat.CombatFixtures.catalog;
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
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.ModifierOperation;
import com.microgames.fallenempire.battle.entities.ModifierSource;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.entities.Weapon;

/**
 * Escenarios base: dos grupos de la misma clase enfrentados en zonas contiguas (3 y 4).
 * Con precisión 1,0 y seguimiento 1,0 la probabilidad de impacto es 0,95 (el tope); la variación fija vale 1,0.
 * Por eso una andanada de N disparos con daño D hace exactamente N x 0,95 x D de daño bruto.
 */
class CombatEngineTest {

    private final CombatEngine engine = new CombatEngine();

    private final BattleSide attacker = side(1L, SideRole.ATTACKER);
    private final BattleSide defender = side(2L, SideRole.DEFENDER);

    // casco 100, escudo 50, blindaje 10, firma 50, sensores 100, adquisición 1,0 (fija el objetivo en el mismo turno)
    private final ShipClass ship = shipClass(1L, "SHIP", 100, 50, 10, 50, 100, 1.0);
    private final Weapon gun = weapon(1L, "GUN", 10, 10, 1);
    private final ShipClassWeapon gunSlot = slot(ship, 1, gun, 2);

    // ---------- Daño ----------

    @Test
    void shieldAbsorbsDamageBeforeTheHull() {
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);

        TurnReport r = engine.resolve(state(1, a, d), catalog(List.of(gunSlot)), new FixedRandom());

        // 10 disparos x 0,95 = 9,5 impactos x 10 = 95 de daño bruto; el escudo (250) lo absorbe todo
        assertEquals(2, r.volleys().size());
        assertEquals(95.0, r.volleys().get(0).damage(), 1e-9);
        assertEquals(155.0, d.getShieldPool(), 1e-9);
        assertEquals(500.0, d.getHullPool(), 1e-9);
        assertEquals(5, d.getShipCount());
        assertFalse(r.finished());
    }

    @Test
    void partialHullDamageLeavesTheShipsThatStillHaveHull() {
        ShipClass bare = shipClass(5L, "BARE", 100, 0, 10, 50, 100, 1.0);
        Weapon heavy = weapon(5L, "HEAVY", 50, 10, 1);
        BattleStack a = stack(10L, attacker, bare, 3, 5);
        BattleStack d = stack(20L, defender, bare, 4, 5);

        TurnReport r = engine.resolve(state(1, a, d), catalog(List.of(slot(bare, 1, heavy, 2))), new FixedRandom());

        // 475 de daño sobre 500 de casco: quedan 25 -> 1 nave (se redondea hacia arriba)
        assertEquals(25.0, d.getHullPool(), 1e-9);
        assertEquals(1, d.getShipCount());
        TurnReport.StackLoss loss = r.losses().stream().filter(l -> l.stackId() == 20L).findFirst().orElseThrow();
        assertEquals(4, loss.shipsLost());
        // morale: perdió el 95 % del casco -> 50 x 0,95 = 47,5
        assertEquals(52.5, defender.getMorale(), 1e-9);
    }

    @Test
    void armorReducesTheDamageThatPassesTheShields() {
        ShipClass armored = shipClass(6L, "ARMORED", 100, 0, 40, 50, 100, 1.0);
        Weapon light = weapon(6L, "LIGHT", 10, 10, 1);       // penetración 10 contra blindaje 40 -> factor 0,25
        BattleStack a = stack(10L, attacker, armored, 3, 5);
        BattleStack d = stack(20L, defender, armored, 4, 5);

        engine.resolve(state(1, a, d), catalog(List.of(slot(armored, 1, light, 2))), new FixedRandom());

        // 95 de daño bruto x 0,25 = 23,75 sobre el casco
        assertEquals(500.0 - 23.75, d.getHullPool(), 1e-9);
    }

    @Test
    void damageModifierOfAGroupOnlyAffectsThatGroup() {
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);
        BattleActiveModifier doubleDamage = modifier(attacker, a, ModifierStat.DAMAGE, ModifierOperation.MULTIPLY, 2.0);

        engine.resolve(stateWith(1, List.of(a, d), List.of(doubleDamage)), catalog(List.of(gunSlot)), new FixedRandom());

        assertEquals(250.0 - 190.0, d.getShieldPool(), 1e-9);    // el grupo bufado hace el doble
        assertEquals(250.0 - 95.0, a.getShieldPool(), 1e-9);     // el enemigo no
    }

    @Test
    void shieldsRegenerateAfterTheBattleUpToTheMaximum() {
        ship.setShieldRegen(4);
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);

        engine.resolve(state(1, a, d), catalog(List.of(gunSlot)), new FixedRandom());

        assertEquals(155.0 + 5 * 4, d.getShieldPool(), 1e-9);
    }

    // ---------- Fin de batalla ----------

    @Test
    void theSideWithNoShipsLeftLosesByAnnihilation() {
        ShipClass bare = shipClass(5L, "BARE", 100, 0, 10, 50, 100, 1.0);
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
        ShipClass bare = shipClass(5L, "BARE", 100, 0, 10, 50, 100, 1.0);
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
        ShipClass bare = shipClass(5L, "BARE", 100, 0, 10, 50, 100, 1.0);
        Weapon heavy = weapon(5L, "HEAVY", 50, 10, 1);
        BattleStack a = stack(10L, attacker, bare, 3, 5);
        BattleStack d = stack(20L, defender, bare, 4, 5);

        TurnReport r = engine.resolve(state(1, a, d), catalog(List.of(slot(bare, 1, heavy, 2))), new FixedRandom());

        assertEquals(0.0, defender.getMorale(), 1e-9);
        assertEquals(BattleEndReason.MORALE, r.endReason());
        assertEquals(SideRole.ATTACKER, r.winner());
    }

    // ---------- Adquisición, cooldown, alcance y visibilidad ----------

    @Test
    void aGroupNeedsSeveralTurnsToAcquireATargetWhenItsAcquisitionIsLow() {
        ShipClass slow = shipClass(7L, "SLOW", 100, 50, 10, 50, 100, 0.5);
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
        ship.setSensors(30);                                      // 30 >= 25 (posición) pero < 50 (identificado)
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);
        assertTrue(engine.resolve(state(1, a, d), catalog(List.of(gunSlot)), new FixedRandom()).volleys().isEmpty());

        gun.setMinVisibility(1);                                  // un arma que solo necesita la posición sí dispara
        BattleStack a2 = stack(11L, attacker, ship, 3, 5);
        BattleStack d2 = stack(21L, defender, ship, 4, 5);
        assertEquals(2, engine.resolve(state(1, a2, d2), catalog(List.of(gunSlot)), new FixedRandom()).volleys().size());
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
    void firingRevealsTheShooterToTheEnemyUntilTheNextTurn() {
        BattleStack a = stack(10L, attacker, ship, 3, 5);
        BattleStack d = stack(20L, defender, ship, 4, 5);
        CombatState st = state(1, a, d);

        engine.resolve(st, catalog(List.of(gunSlot)), new FixedRandom());

        boolean revealed = st.visibilities().stream().anyMatch(v ->
                v.getObserverSide() == defender && v.getTargetStack() == a && v.getRevealedUntilTurn() == 2);
        assertTrue(revealed);
    }

    // ---------- Intercepción ----------

    @Test
    void antiAirCapacityInTheTargetZoneCancelsInterceptableShots() {
        ShipClass attackerClass = shipClass(2L, "ATT", 100, 0, 10, 50, 100, 1.0);
        Weapon missile = weapon(2L, "MISSILE", 10, 10, 1);
        missile.setInterceptable(true);
        ShipClass defenderClass = shipClass(3L, "DEF", 100, 0, 10, 50, 100, 1.0);
        Weapon antiAir = weapon(3L, "AA", 1, 1, 1);
        antiAir.setInterceptCapacity(1);

        BattleStack a = stack(10L, attacker, attackerClass, 3, 5);       // 5 naves x 2 montajes = 10 misiles
        BattleStack d = stack(20L, defender, defenderClass, 4, 1);       // 1 nave x 4 montajes = intercepta 4
        CombatCatalog cat = catalog(List.of(slot(attackerClass, 1, missile, 2), slot(defenderClass, 1, antiAir, 4)));

        TurnReport r = engine.resolve(state(1, a, d), cat, new FixedRandom());

        TurnReport.VolleyReport volley = r.volleys().stream()
                .filter(v -> v.shooterStackId() == 10L).findFirst().orElseThrow();
        assertEquals(10, volley.shots());
        assertEquals(4, volley.intercepted());
        assertEquals(6 * 0.95, volley.hits(), 1e-9);
    }

    // ---------- Recursos del bando ----------

    @Test
    void reconGroupsRaiseIntelligenceUpToTheSharedCap() {
        OrderType recon = new OrderType();
        recon.setCode("RECON");
        recon.setIntelligencePerTurn(5.0);

        BattleStack r1 = stack(10L, attacker, ship, 3, 5);
        BattleStack r2 = stack(11L, attacker, ship, 3, 5);
        for (BattleStack s : List.of(r1, r2)) {
            s.setMissionPhase(MissionPhase.ON_STATION);
            s.setStatus(StackStatus.ON_MISSION);
            s.setMissionOrder(recon);
        }
        BattleStack d = stack(20L, defender, ship, 4, 5);
        attacker.setIntelligence(98);
        defender.setIntelligence(50);

        engine.resolve(state(1, r1, r2, d), catalog(List.of(gunSlot)), new FixedRandom());

        assertEquals(100.0, attacker.getIntelligence(), 1e-9);   // 98 - 2 + 10 = 106 -> tope 100
        assertEquals(48.0, defender.getIntelligence(), 1e-9);    // sin reconocimiento solo decae
    }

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
        return new CombatState(turn, 4, List.of(attacker, defender), stacks, new ArrayList<>(), new ArrayList<>(),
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
