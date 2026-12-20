package com.microgames.fallenempire.battle.combat;

import static com.microgames.fallenempire.battle.combat.CombatFixtures.catalog;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.heldIntel;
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
import com.microgames.fallenempire.battle.entities.BattleActiveModifier;
import com.microgames.fallenempire.battle.entities.ModifierSource;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.ModifierOperation;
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
    private final ShipClass sharpShip = shipClass(3L, "SHARP", 100, 0, 0, 50, 1000, 1.0);   // llega al objetivo en un tick

    {
        // sensores afinados para un grupo pequeño en su misma zona: calidad casi 1
        sharpShip.setSensorFocus(0);
        sharpShip.setSensorAmplitude(500);
    }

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
        assertEquals(0, info(st, defender, recon), 1e-9);
        // sin poder atacar, tampoco gana fijaciones
        assertTrue(st.acquisitions().stream().noneMatch(a -> a.getAttackerStack() == recon && a.getProgress() > 0));
    }

    @Test
    void aDetectedCovertGroupDoesNotFireUntilAttackedButItsMissionFails() {
        BattleStack recon = covert(stack(10L, attacker, scout, 5, 2));
        BattleStack enemy = stack(20L, defender, sharpShip, 5, 1);

        CombatState st = state(recon, enemy, 25);    // el enemigo ya lo iba siguiendo
        TurnReport r = engine.resolve(st, cat, new FixedRandom());

        // sensores afinados para él en su zona: lo Posiciona
        assertTrue(info(st, defender, recon) >= IntelLevel.ANALYZING.threshold());
        assertTrue(r.volleys().stream().noneMatch(v -> v.shooterStackId() == 10L), "nadie le disparó: no entra en combate");
        assertEquals(List.of(10L), r.failedMissionStackIds());
    }

    @Test
    void aLowerSignatureLowersTheEnemyTargetAndTheIntelFallsTowardsIt() {
        BattleStack recon = covert(stack(10L, attacker, scout, 5, 2));
        BattleStack enemy = stack(20L, defender, sharpShip, 5, 1);
        BattleActiveModifier stealth = new BattleActiveModifier();          // firma ×0,001: señal ×0,03, el objetivo cae a 0
        stealth.setSide(attacker);
        stealth.setStack(recon);
        stealth.setModifierSource(ModifierSource.ORDER);
        stealth.setSourceCode("TEST");
        stealth.setStat(ModifierStat.SIGNATURE);
        stealth.setOperation(ModifierOperation.MULTIPLY);
        stealth.setAmount(0.001);
        stealth.setExpiresAtTurn(99);

        CombatState st = state(recon, enemy, 25, List.of(stealth));
        TurnReport r = engine.resolve(st, cat, new FixedRandom());

        // no resta de golpe: baja al ritmo de pérdida (fuera del radar, el 35 % por tick)
        assertEquals(25 * (1 - IntelFormulas.lossRate(25, 0, 1)), info(st, defender, recon), 1e-9);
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
    void aReconDetectedOnItsWayBackReturnsFireIfAttackedAndBurnsItsAfterburnersWithoutFailing() {
        BattleStack recon = returning(covert(stack(10L, attacker, scout, 5, 2)));
        BattleStack enemy = stack(20L, defender, sharpShip, 5, 1);

        CombatState st = state(recon, enemy, 70);         // posicionado
        // conserva la fijación que hizo en destino (de viaje no se fija blanco)
        BattleAcquisition lock = new BattleAcquisition();
        lock.setAttackerStack(recon);
        lock.setTargetStack(enemy);
        lock.setProgress(1.0);
        st.acquisitions().add(lock);
        recon.setLastAttackedTurn(st.turn() - 1);         // le dispararon el tick anterior: entra en combate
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

        CombatState st = state(bomber, enemy, 95);          // escaneado: el enemigo puede dispararle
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

        CombatState detected = state(bomber, enemy, 70);   // posicionado
        detected.acquisitions().add(lock(bomber, enemy));   // ya lo tenía fijado, pero nadie le ha disparado
        TurnReport r = engine.resolve(detected, cat, new FixedRandom());
        assertTrue(r.volleys().stream().noneMatch(v -> v.shooterStackId() == 10L), "detectado sin ser atacado: no dispara");
        assertTrue(r.failedMissionStackIds().isEmpty(), "sin ser atacado no fracasa");

        BattleStack bomber2 = outbound(covert(stack(10L, attacker, scout, 5, 2)));
        bomber2.getMissionOrder().setCovertStrike(true);
        BattleStack shooter = stack(20L, defender, sharpShip, 5, 1);
        CombatState st = state(bomber2, shooter, 95);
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

    /** Estado sin inteligencia del defensor sobre el primer grupo (como tras lanzar la misión). */
    private CombatState state(BattleStack own, BattleStack enemy) {
        return state(own, enemy, 0);
    }

    private CombatState state(BattleStack own, BattleStack enemy, double enemyInfo) {
        return state(own, enemy, enemyInfo, heldIntel(List.of(attacker, defender), List.of()));
    }

    /** El defensor tiene 'enemyInfo' sobre el primer grupo; el atacante conoce del todo al segundo. */
    private CombatState state(BattleStack own, BattleStack enemy, double enemyInfo,
                              List<BattleActiveModifier> modifiers) {
        BattleVisibility row = new BattleVisibility();
        row.setObserverSide(defender);
        row.setTargetStack(own);
        row.setIntel(enemyInfo);
        BattleVisibility known = new BattleVisibility();
        known.setObserverSide(attacker);
        known.setTargetStack(enemy);
        known.setIntel(IntelFormulas.INTEL_MAX);
        return new CombatState(1, 4, List.of(attacker, defender), List.of(own, enemy),
                new ArrayList<>(List.of(row, known)), new ArrayList<>(), modifiers);
    }

    private static BattleStack covert(BattleStack s) {
        OrderType recon = new OrderType();
        recon.setCode("RECON");
        recon.setCovert(true);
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
                .findFirst().orElseThrow().getIntel();
    }
}
