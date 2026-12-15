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
import com.microgames.fallenempire.battle.entities.SensorType;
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

    // casco, escudo, blindaje, firma, sensores (potencia), adquisición
    private final ShipClass fighter = sensed(sized(shipClass(1L, "FIGHTER", 20, 0, 0, 10, 200, 0.5), ShipSize.SMALL),
            SensorType.PROXIMITY);
    private final ShipClass cruiser = sensed(sized(shipClass(2L, "CRUISER", 300, 0, 0, 50, 85, 0.5), ShipSize.MEDIUM),
            SensorType.LONG_RANGE);
    private final ShipClass battleship = sensed(sized(shipClass(3L, "BATTLESHIP", 800, 0, 0, 100, 80, 0.5),
            ShipSize.LARGE), SensorType.LONG_RANGE);
    private final ShipClass blind = sized(shipClass(4L, "BLIND", 100, 0, 0, 50, 0, 0.5), ShipSize.MEDIUM);

    @Test
    void theInformationStartsAtTheFloorAndApproachesItsCap() {
        BattleStack observer = stack(10L, attacker, cruiser, 2, 1);
        BattleStack farBattleship = stack(21L, defender, battleship, 6, 1);   // línea a línea: 4 zonas
        double cap = 85 * Math.pow(0.85, 4);                                   // ~44,4

        CombatState st = state(1, List.of(observer, farBattleship), new ArrayList<>());
        engine.resolve(st, cat, new FixedRandom());
        assertEquals(10 + 0.2 * (cap - 10), row(st, attacker, farBattleship).getInfo(), 1e-9);
        assertEquals(0, row(st, attacker, farBattleship).getVisibilityLevel());

        for (int turn = 2; turn <= 60; turn++) {
            engine.resolve(state(turn, List.of(observer, farBattleship), st.visibilities()), cat, new FixedRandom());
        }
        assertEquals(cap, row(st, attacker, farBattleship).getInfo(), 1e-3);
        assertEquals(1, row(st, attacker, farBattleship).getVisibilityLevel());   // posición fijada: se le puede disparar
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

        // el tope pasa a 100: caza 10 + 0,2 x 90 + 40; crucero 10 + 0,2 x 90 + 25 x detectabilidad
        assertEquals(68.0, row(t1, attacker, enemyFighter).getInfo(), 1e-9);
        assertEquals(28 + 25 * InfoFormulas.detectability(50), row(t1, attacker, enemyCruiser).getInfo(), 1e-9);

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

        // los sensores de proximidad dan tope 100 en su zona, pero se llega poco a poco: 10 + 0,2 x 90
        assertEquals(28.0, row(st, attacker, enemyFighter).getInfo(), 1e-9);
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

        // pierde según el tamaño y luego decae hacia el suelo (el observador no ve nada): x - 0,2 x (x - 10)
        assertEquals(40 - 0.2 * 30, row(st, attacker, smallBack).getInfo(), 1e-9);
        assertEquals(90 - 0.2 * 80, row(st, attacker, largeBack).getInfo(), 1e-9);
        assertEquals(100 - 0.2 * 90, row(st, attacker, smallForward).getInfo(), 1e-9);   // avanzar no resta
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

        assertEquals(50 - 0.2 * 40, row(st, attacker, enemy).getInfo(), 1e-9);   // solo decae hacia el suelo
    }

    // ---------- Ayudas ----------

    private CombatState state(int turn, List<BattleStack> stacks, List<BattleVisibility> rows) {
        return new CombatState(turn, 4, List.of(attacker, defender), stacks, rows, new ArrayList<>(), List.of());
    }

    private static ShipClass sensed(ShipClass c, SensorType type) {
        c.setSensorType(type);
        return c;
    }

    private static ShipClass sized(ShipClass c, ShipSize size) {
        c.setSize(size);
        return c;
    }

    private static void onRecon(BattleStack s) {
        OrderType recon = new OrderType();
        recon.setCode("RECON");
        recon.setReconZoneInfo(40);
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
