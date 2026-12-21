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
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import com.microgames.fallenempire.battle.mechanics.signature.Signatures;

/**
 * Reconocimiento en combate: armas bloqueadas, responde el mismo tick en que le disparan y fracasa, se cancela al
 * llegar el enemigo a Analizando, y de vuelta o cancelado no dispara (FireControl, Reconnaissance.outcome).
 */
class CombatReconnaissanceTest {

    private final CombatEngine engine = new CombatEngine();

    private final BattleSide attacker = side(1L, SideRole.ATTACKER);
    private final BattleSide defender = side(2L, SideRole.DEFENDER);

    private final ShipClass scout = shipClass(1L, "SCOUT", 20, 0, 0, 10, 1000, 1.0);
    private final ShipClass blindShip = shipClass(2L, "BLIND", 100, 0, 0, 50, 0, 1.0);   // sin sensores

    private final Weapon gun = weapon(1L, "GUN", 1, 1, 0);
    private final CombatCatalog cat = catalog(List.of(slot(scout, 1, gun, 1), slot(blindShip, 1, gun, 1)));

    @Test
    void hiddenInItsMissionItDoesNotFire() {
        BattleStack recon = recon(stack(10L, attacker, scout, 5, 2), MissionPhase.ON_STATION);
        BattleStack enemy = stack(20L, defender, blindShip, 5, 1);
        enemy.setSlot1ReadyAtTurn(99);

        CombatState st = state(recon, enemy, 0);
        st.acquisitions().add(lock(recon, enemy));
        TurnReport r = engine.resolve(st, cat, new FixedRandom());

        assertTrue(r.volleys().isEmpty());
        assertTrue(r.failedMissionStackIds().isEmpty());
        assertTrue(r.cancelledMissionStackIds().isEmpty());
    }

    @Test
    void whenTheEnemyReachesAnalyzingTheMissionIsCancelled() {
        BattleStack recon = recon(stack(10L, attacker, scout, 5, 2), MissionPhase.OUTBOUND);
        BattleStack enemy = stack(20L, defender, blindShip, 5, 1);
        enemy.setSlot1ReadyAtTurn(99);   // lo ve, pero no le dispara

        TurnReport r = engine.resolve(state(recon, enemy, IntelLevel.ANALYZING.threshold()), cat, new FixedRandom());

        assertEquals(List.of(10L), r.cancelledMissionStackIds());
        assertTrue(r.failedMissionStackIds().isEmpty());
    }

    @Test
    void attackedInItsMissionItReturnsFireTheSameTickAndFails() {
        BattleStack recon = recon(stack(10L, attacker, scout, 5, 2), MissionPhase.ON_STATION);
        BattleStack enemy = stack(20L, defender, blindShip, 5, 1);

        CombatState st = state(recon, enemy, IntelFormulas.INTEL_MAX);
        st.acquisitions().add(lock(enemy, recon));
        st.acquisitions().add(lock(recon, enemy));
        TurnReport r = engine.resolve(st, cat, new FixedRandom());

        assertTrue(r.volleys().stream().anyMatch(v -> v.targetStackId() == 10L), "le disparan");
        assertTrue(r.volleys().stream().anyMatch(v -> v.shooterStackId() == 10L), "responde en el mismo tick");
        assertEquals(List.of(10L), r.failedMissionStackIds());
        assertTrue(r.cancelledMissionStackIds().isEmpty(), "el fracaso manda sobre la cancelación");
    }

    @Test
    void cancelledOrOnItsWayBackItDoesNotReturnFire() {
        BattleStack cancelled = recon(stack(10L, attacker, scout, 5, 2), MissionPhase.CANCELLED);
        BattleStack enemy = stack(20L, defender, blindShip, 5, 1);
        CombatState st = state(cancelled, enemy, IntelFormulas.INTEL_MAX);
        st.acquisitions().add(lock(enemy, cancelled));
        st.acquisitions().add(lock(cancelled, enemy));
        TurnReport r = engine.resolve(st, cat, new FixedRandom());
        assertTrue(r.volleys().stream().noneMatch(v -> v.shooterStackId() == 10L), "cancelada: solo las bengalas");
        assertEquals(List.of(10L), r.failedMissionStackIds());

        BattleStack back = recon(stack(11L, attacker, scout, 5, 2), MissionPhase.RETURNING);
        BattleStack enemy2 = stack(21L, defender, blindShip, 5, 1);
        CombatState st2 = state(back, enemy2, IntelFormulas.INTEL_MAX);
        st2.acquisitions().add(lock(enemy2, back));
        st2.acquisitions().add(lock(back, enemy2));
        TurnReport r2 = engine.resolve(st2, cat, new FixedRandom());
        assertTrue(r2.volleys().stream().noneMatch(v -> v.shooterStackId() == 11L));
        assertTrue(r2.failedMissionStackIds().isEmpty(), "volviendo de una misión cumplida no fracasa");
        assertEquals(List.of(11L), r2.afterburnerReturnStackIds());
    }

    @Test
    void onStationItsSensorsDoNotEmit() {
        BattleStack recon = recon(stack(10L, attacker, scout, 5, 2), MissionPhase.ON_STATION);
        scout.setSensorEmission(50);
        recon.setSensorMode(SensorMode.ACTIVE);   // lo que eligió el jugador no cuenta
        StatResolver stats = new StatResolver(List.of(), 1);
        assertEquals(0, Signatures.electronicEmission(stats, recon), 1e-9);
        recon.setMissionPhase(MissionPhase.NONE);
        recon.setMissionOrder(null);
        assertTrue(Signatures.electronicEmission(stats, recon) > 0, "sin misión, en activo emite");
    }

    // ---------- Ayudas ----------

    /** El defensor tiene 'enemyInfo' sobre el primer grupo; el atacante conoce del todo al segundo. */
    private CombatState state(BattleStack own, BattleStack enemy, double enemyInfo) {
        BattleVisibility row = new BattleVisibility();
        row.setObserverSide(defender);
        row.setTargetStack(own);
        row.setIntel(enemyInfo);
        BattleVisibility known = new BattleVisibility();
        known.setObserverSide(attacker);
        known.setTargetStack(enemy);
        known.setIntel(IntelFormulas.INTEL_MAX);
        return new CombatState(1, 4, List.of(attacker, defender), List.of(own, enemy),
                new ArrayList<>(List.of(row, known)), new ArrayList<>(),
                heldIntel(List.of(attacker, defender), List.of()));
    }

    private static BattleStack recon(BattleStack s, MissionPhase phase) {
        OrderType order = new OrderType();
        order.setCode(Reconnaissance.ORDER_CODE);
        order.setBehavior(OrderBehavior.RECONNAISSANCE);
        order.setThrottle(Reconnaissance.MISSION_THROTTLE);
        s.setMissionOrder(order);
        s.setMissionPhase(phase);
        s.setOriginZone(s.getZoneIndex());
        s.setStatus(phase == MissionPhase.ON_STATION ? StackStatus.ON_MISSION : StackStatus.IN_TRANSIT);
        return s;
    }

    private static BattleAcquisition lock(BattleStack attacker, BattleStack target) {
        BattleAcquisition a = new BattleAcquisition();
        a.setAttackerStack(attacker);
        a.setTargetStack(target);
        a.setProgress(1.0);
        return a;
    }
}
