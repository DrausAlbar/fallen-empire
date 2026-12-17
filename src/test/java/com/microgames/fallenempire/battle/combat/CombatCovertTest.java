package com.microgames.fallenempire.battle.combat;

import static com.microgames.fallenempire.battle.combat.CombatFixtures.catalog;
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
import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.entities.Weapon;

/** Misiones encubiertas (reconocimiento): no inician ataques; si las detectan devuelven el fuego y fracasan. */
class CombatCovertTest {

    private final CombatEngine engine = new CombatEngine();

    private final BattleSide attacker = side(1L, SideRole.ATTACKER);
    private final BattleSide defender = side(2L, SideRole.DEFENDER);

    // casco, escudo, blindaje, firma, sensores, adquisición (1,0: fija el blanco en el mismo turno)
    private final ShipClass scout = shipClass(1L, "SCOUT", 20, 0, 0, 10, 1000, 1.0);   // ve del todo al enemigo
    private final ShipClass blindShip = shipClass(2L, "BLIND", 100, 0, 0, 50, 0, 1.0);
    private final ShipClass sharpShip = shipClass(3L, "SHARP", 100, 0, 0, 50, 1000, 1.0);   // tope 100 a cualquier distancia

    private final Weapon gun = weapon(1L, "GUN", 1, 1, 0);
    private final CombatCatalog cat = catalog(List.of(
            slot(scout, 1, gun, 1), slot(blindShip, 1, gun, 1), slot(sharpShip, 1, gun, 1)));

    @Test
    void anUndetectedCovertGroupDoesNotStartAnAttack() {
        BattleStack recon = covert(stack(10L, attacker, scout, 5, 2));
        BattleStack enemy = stack(20L, defender, blindShip, 5, 1);          // sin sensores: no lo detecta

        CombatState st = state(recon, enemy);
        TurnReport r = engine.resolve(st, cat, new FixedRandom());

        assertTrue(r.volleys().stream().noneMatch(v -> v.shooterStackId() == 10L));
        assertTrue(r.failedMissionStackIds().isEmpty());
        assertEquals(InfoFormulas.INFO_FLOOR, info(st, defender, recon), 1e-9);
        // sin poder atacar, tampoco gana fijaciones
        assertTrue(st.acquisitions().stream().noneMatch(a -> a.getAttackerStack() == recon && a.getProgress() > 0));
    }

    @Test
    void aDetectedCovertGroupReturnsFireAndItsMissionFails() {
        BattleStack recon = covert(stack(10L, attacker, scout, 5, 2));
        BattleStack enemy = stack(20L, defender, sharpShip, 5, 1);

        CombatState st = state(recon, enemy, 25);    // el enemigo ya lo iba siguiendo
        TurnReport r = engine.resolve(st, cat, new FixedRandom());

        // sensores muy potentes en su zona: aun con el sigilo le fija la posición
        assertTrue(info(st, defender, recon) >= InfoFormulas.POSITION_INFO);
        assertTrue(r.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L));
        assertEquals(List.of(10L), r.failedMissionStackIds());
    }

    @Test
    void theDetectionFactorSlowsDownTheEnemyInformation() {
        BattleStack recon = covert(stack(10L, attacker, scout, 5, 2));
        recon.getMissionOrder().setDetectionFactor(0.01);                   // casi no gana nada sobre él
        BattleStack enemy = stack(20L, defender, sharpShip, 5, 1);

        CombatState st = state(recon, enemy, 25);
        TurnReport r = engine.resolve(st, cat, new FixedRandom());

        assertTrue(info(st, defender, recon) < 25);                         // pierde la pista: baja hacia el suelo
        assertTrue(r.failedMissionStackIds().isEmpty());
    }

    @Test
    void anUndetectedGroupOnItsWayBackDoesNotFire() {
        BattleStack recon = returning(covert(stack(10L, attacker, scout, 5, 2)));
        BattleStack enemy = stack(20L, defender, blindShip, 5, 1);

        TurnReport r = engine.resolve(state(recon, enemy), cat, new FixedRandom());

        assertTrue(r.volleys().stream().noneMatch(v -> v.shooterStackId() == 10L));
        assertTrue(r.failedMissionStackIds().isEmpty());
    }

    @Test
    void aReconDetectedOnItsWayBackReturnsFireAndBurnsItsAfterburnersWithoutFailing() {
        BattleStack recon = returning(covert(stack(10L, attacker, scout, 5, 2)));
        BattleStack enemy = stack(20L, defender, sharpShip, 5, 1);

        CombatState st = state(recon, enemy, 25);
        // conserva la fijación que hizo en destino (de viaje no se fija blanco)
        BattleAcquisition lock = new BattleAcquisition();
        lock.setAttackerStack(recon);
        lock.setTargetStack(enemy);
        lock.setProgress(1.0);
        st.acquisitions().add(lock);
        TurnReport r = engine.resolve(st, cat, new FixedRandom());

        // aunque va de viaje, devuelve el fuego; en la vuelta no fracasa: enciende los postquemadores
        assertTrue(r.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L));
        assertTrue(r.failedMissionStackIds().isEmpty());
        assertEquals(List.of(10L), r.afterburnerReturnStackIds());
    }

    @Test
    void aBombardAttacksAtItsDestinationAndDoesNotFailThere() {
        BattleStack bomber = covert(stack(10L, attacker, scout, 5, 2));
        bomber.getMissionOrder().setCovertStrike(true);
        BattleStack enemy = stack(20L, defender, sharpShip, 5, 1);

        TurnReport r = engine.resolve(state(bomber, enemy, 25), cat, new FixedRandom());

        assertTrue(r.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L));
        assertTrue(r.failedMissionStackIds().isEmpty());          // en destino ataca a la vista: no fracasa
    }

    @Test
    void aBombardOnItsWayBackDoesNotFireAndCannotFail() {
        BattleStack bomber = returning(covert(stack(10L, attacker, scout, 5, 2)));
        bomber.getMissionOrder().setCovertStrike(true);
        BattleStack enemy = stack(20L, defender, sharpShip, 5, 1);

        CombatState st = state(bomber, enemy, 80);          // identificado: el enemigo puede dispararle
        st.acquisitions().add(lock(bomber, enemy));
        st.acquisitions().add(lock(enemy, bomber));
        TurnReport r = engine.resolve(st, cat, new FixedRandom());

        assertTrue(r.volleys().stream().noneMatch(v -> v.shooterStackId() == 10L));
        assertTrue(r.volleys().stream().anyMatch(v -> v.targetStackId() == 10L), "lo ven y le disparan");
        assertTrue(r.failedMissionStackIds().isEmpty());
    }

    @Test
    void aBombardOnItsWayOnlyFailsWhenItIsAttacked() {
        BattleStack bomber = outbound(covert(stack(10L, attacker, scout, 5, 2)));
        bomber.getMissionOrder().setCovertStrike(true);
        BattleStack enemy = stack(20L, defender, sharpShip, 5, 1);
        enemy.setSlot1ReadyAtTurn(99);                       // lo detecta, pero no le dispara

        CombatState detected = state(bomber, enemy, 25);
        detected.acquisitions().add(lock(bomber, enemy));   // ya lo tenía fijado: devuelve el fuego en cuanto lo ven
        TurnReport r = engine.resolve(detected, cat, new FixedRandom());
        assertTrue(r.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L), "detectado: devuelve el fuego");
        assertTrue(r.failedMissionStackIds().isEmpty(), "sin ser atacado no fracasa");

        BattleStack bomber2 = outbound(covert(stack(10L, attacker, scout, 5, 2)));
        bomber2.getMissionOrder().setCovertStrike(true);
        BattleStack shooter = stack(20L, defender, sharpShip, 5, 1);
        CombatState st = state(bomber2, shooter, 80);
        st.acquisitions().add(lock(shooter, bomber2));
        TurnReport attacked = engine.resolve(st, cat, new FixedRandom());
        assertTrue(attacked.volleys().stream().anyMatch(v -> v.targetStackId() == 10L));
        assertEquals(List.of(10L), attacked.failedMissionStackIds());
    }

    @Test
    void aGroupThatIsNotCovertFiresNormally() {
        BattleStack normal = stack(10L, attacker, scout, 5, 2);
        BattleStack enemy = stack(20L, defender, blindShip, 5, 1);

        TurnReport r = engine.resolve(state(normal, enemy), cat, new FixedRandom());

        assertTrue(r.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L));
    }

    // ---------- Ayudas ----------

    /** Estado con la información del defensor sobre el primer grupo ya en el suelo (como tras lanzar la misión). */
    private CombatState state(BattleStack own, BattleStack enemy) {
        return state(own, enemy, InfoFormulas.INFO_FLOOR);
    }

    /** El defensor tiene 'enemyInfo' sobre el primer grupo; el atacante conoce del todo al segundo. */
    private CombatState state(BattleStack own, BattleStack enemy, double enemyInfo) {
        BattleVisibility row = new BattleVisibility();
        row.setObserverSide(defender);
        row.setTargetStack(own);
        row.setInfo(enemyInfo);
        row.setLastZone(own.getZoneIndex());
        BattleVisibility known = new BattleVisibility();
        known.setObserverSide(attacker);
        known.setTargetStack(enemy);
        known.setInfo(InfoFormulas.INFO_MAX);
        known.setLastZone(enemy.getZoneIndex());
        return new CombatState(1, 4, List.of(attacker, defender), List.of(own, enemy),
                new ArrayList<>(List.of(row, known)), new ArrayList<>(), List.of());
    }

    private static BattleStack covert(BattleStack s) {
        OrderType recon = new OrderType();
        recon.setCode("RECON");
        recon.setCovert(true);
        recon.setDetectionFactor(0.8);
        s.setMissionOrder(recon);
        s.setMissionPhase(MissionPhase.ON_STATION);
        s.setStatus(StackStatus.ON_MISSION);
        return s;
    }

    private static BattleAcquisition lock(BattleStack attacker, BattleStack target) {
        BattleAcquisition a = new BattleAcquisition();
        a.setAttackerStack(attacker);
        a.setTargetStack(target);
        a.setProgress(1.0);
        return a;
    }

    /** De camino al destino, en tránsito. */
    private static BattleStack outbound(BattleStack s) {
        s.setMissionPhase(MissionPhase.OUTBOUND);
        s.setStatus(StackStatus.IN_TRANSIT);
        return s;
    }

    /** De vuelta al origen: en viaje (no dispara salvo que lo detecten). */
    private static BattleStack returning(BattleStack s) {
        s.setMissionPhase(MissionPhase.RETURNING);
        s.setStatus(StackStatus.IN_TRANSIT);
        return s;
    }

    private static double info(CombatState st, BattleSide observer, BattleStack target) {
        return st.visibilities().stream()
                .filter(v -> v.getObserverSide() == observer && v.getTargetStack() == target)
                .findFirst().orElseThrow().getInfo();
    }
}
