package com.microgames.fallenempire.battle.combat;

import static com.microgames.fallenempire.battle.combat.CombatFixtures.catalog;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.shipClass;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.side;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.stack;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.combat.CombatFixtures.FixedRandom;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;

/**
 * Información de cada bando sobre los grupos enemigos: nivel inicial, decaimiento, reconocimiento y retroceso.
 * Sin armas: aquí solo cuenta el paso de visibilidad.
 */
class CombatInfoTest {

    private final CombatEngine engine = new CombatEngine();
    private final CombatCatalog cat = catalog(List.of());

    private final BattleSide attacker = side(1L, SideRole.ATTACKER);
    private final BattleSide defender = side(2L, SideRole.DEFENDER);

    // casco, escudo, blindaje, firma, sensores, adquisición
    private final ShipClass fighter = sized(shipClass(1L, "FIGHTER", 20, 0, 0, 10, 20, 0.5), ShipSize.SMALL);
    private final ShipClass cruiser = sized(shipClass(2L, "CRUISER", 300, 0, 0, 50, 50, 0.5), ShipSize.MEDIUM);
    private final ShipClass battleship = sized(shipClass(3L, "BATTLESHIP", 800, 0, 0, 100, 40, 0.5), ShipSize.LARGE);
    private final ShipClass blind = sized(shipClass(4L, "BLIND", 100, 0, 0, 50, 0, 0.5), ShipSize.MEDIUM);

    @Test
    void theFirstCalculationStartsAtThePassiveRestLevel() {
        BattleStack observer = stack(10L, attacker, cruiser, 2, 1);
        BattleStack farFighter = stack(20L, defender, fighter, 5, 10);    // 50 x 0,1 x 5 x 0,125 = 3,125 -> 20,8
        BattleStack farBattleship = stack(21L, defender, battleship, 5, 1);   // 31,25 -> 208 -> 100

        CombatState st = state(1, List.of(observer, farFighter, farBattleship), new ArrayList<>());
        engine.resolve(st, cat, new FixedRandom());

        assertEquals(3.125 / InfoFormulas.DECAY, row(st, attacker, farFighter).getInfo(), 1e-9);
        assertEquals(0, row(st, attacker, farFighter).getVisibilityLevel());
        assertEquals(100.0, row(st, attacker, farBattleship).getInfo(), 1e-9);
        assertEquals(2, row(st, attacker, farBattleship).getVisibilityLevel());
    }

    @Test
    void reconOnStationAddsInformationEveryTurnOnItsZoneAndTheNextOne() {
        BattleStack recon = stack(10L, attacker, fighter, 5, 2);
        onRecon(recon);
        BattleStack enemyFighter = stack(20L, defender, fighter, 5, 10);   // misma zona
        BattleStack enemyCruiser = stack(21L, defender, cruiser, 6, 1);    // zona siguiente hacia el enemigo
        List<BattleVisibility> rows = new ArrayList<>(List.of(
                existing(attacker, enemyFighter, InfoFormulas.INFO_FLOOR, 5),
                existing(attacker, enemyCruiser, InfoFormulas.INFO_FLOOR, 6)));

        CombatState t1 = state(1, List.of(recon, enemyFighter, enemyCruiser), rows);
        engine.resolve(t1, cat, new FixedRandom());

        // caza: 10 x 0,85 + pasiva (20 x 0,1 x 5 = 10) + 55
        assertEquals(73.5, row(t1, attacker, enemyFighter).getInfo(), 1e-9);
        // crucero: 8,5 + pasiva (20 x 0,5 x 5 x 0,5 = 25) + 25 x 50/70
        assertEquals(8.5 + 25 + 25 * 50.0 / 70, row(t1, attacker, enemyCruiser).getInfo(), 1e-9);

        CombatState t2 = state(2, List.of(recon, enemyFighter, enemyCruiser), t1.visibilities());
        engine.resolve(t2, cat, new FixedRandom());
        assertEquals(100.0, row(t2, attacker, enemyFighter).getInfo(), 1e-9);   // dos turnos bastan para un caza
    }

    @Test
    void withoutReconTheSameGroupOnlyGetsThePassiveGain() {
        BattleStack idle = stack(10L, attacker, fighter, 5, 2);
        BattleStack enemyFighter = stack(20L, defender, fighter, 5, 10);
        List<BattleVisibility> rows = new ArrayList<>(List.of(
                existing(attacker, enemyFighter, InfoFormulas.INFO_FLOOR, 5)));

        CombatState st = state(1, List.of(idle, enemyFighter), rows);
        engine.resolve(st, cat, new FixedRandom());

        assertEquals(18.5, row(st, attacker, enemyFighter).getInfo(), 1e-9);
    }

    @Test
    void aRetreatingTargetLosesInformationBySize() {
        BattleStack observer = stack(10L, attacker, blind, 2, 1);          // sin sensores: sin ganancia pasiva
        // el defensor retrocede subiendo el índice: de 5 a 6 es una zona hacia su lado
        BattleStack smallBack = stack(20L, defender, fighter, 6, 10);
        BattleStack largeBack = stack(21L, defender, battleship, 6, 1);
        BattleStack smallForward = stack(22L, defender, fighter, 4, 10);
        List<BattleVisibility> rows = new ArrayList<>(List.of(
                existing(attacker, smallBack, 100, 5),
                existing(attacker, largeBack, 100, 5),
                existing(attacker, smallForward, 100, 5)));

        CombatState st = state(1, List.of(observer, smallBack, largeBack, smallForward), rows);
        engine.resolve(st, cat, new FixedRandom());

        assertEquals(100 * 0.4 * 0.85, row(st, attacker, smallBack).getInfo(), 1e-9);
        assertEquals(100 * 0.9 * 0.85, row(st, attacker, largeBack).getInfo(), 1e-9);
        assertEquals(85.0, row(st, attacker, smallForward).getInfo(), 1e-9);      // avanzar no resta
        assertEquals(6, row(st, attacker, smallBack).getLastZone());
    }

    @Test
    void groupsInTransitGiveNoPassiveInformation() {
        BattleStack moving = stack(10L, attacker, cruiser, 5, 1);
        moving.setStatus(StackStatus.IN_TRANSIT);
        BattleStack enemy = stack(20L, defender, cruiser, 5, 1);
        List<BattleVisibility> rows = new ArrayList<>(List.of(existing(attacker, enemy, 50, 5)));

        CombatState st = state(1, List.of(moving, enemy), rows);
        engine.resolve(st, cat, new FixedRandom());

        assertEquals(42.5, row(st, attacker, enemy).getInfo(), 1e-9);   // solo decae
    }

    // ---------- Ayudas ----------

    private CombatState state(int turn, List<BattleStack> stacks, List<BattleVisibility> rows) {
        return new CombatState(turn, 4, List.of(attacker, defender), stacks, rows, new ArrayList<>(), List.of());
    }

    private static ShipClass sized(ShipClass c, ShipSize size) {
        c.setSize(size);
        return c;
    }

    private static void onRecon(BattleStack s) {
        OrderType recon = new OrderType();
        recon.setCode("RECON");
        recon.setReconZoneInfo(55);
        recon.setReconNextZoneInfo(25);
        s.setMissionOrder(recon);
        s.setMissionPhase(MissionPhase.ON_STATION);
        s.setStatus(StackStatus.ON_MISSION);
    }

    private static BattleVisibility existing(BattleSide observer, BattleStack target, double info, int lastZone) {
        BattleVisibility v = new BattleVisibility();
        v.setObserverSide(observer);
        v.setTargetStack(target);
        v.setInfo(info);
        v.setLastZone(lastZone);
        v.setVisibilityLevel(InfoFormulas.level(info));
        return v;
    }

    private static BattleVisibility row(CombatState st, BattleSide observer, BattleStack target) {
        return st.visibilities().stream()
                .filter(v -> v.getObserverSide() == observer && v.getTargetStack() == target)
                .findFirst().orElseThrow();
    }
}
