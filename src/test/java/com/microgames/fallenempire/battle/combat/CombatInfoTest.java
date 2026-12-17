package com.microgames.fallenempire.battle.combat;

import static com.microgames.fallenempire.battle.combat.CombatFixtures.catalog;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.shipClass;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.side;
import static com.microgames.fallenempire.battle.combat.CombatFixtures.stack;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
 * Información de cada bando sobre los grupos enemigos: nivel inicial, equilibrio entre ganancia y pérdida, reconocimiento y retroceso.
 * Sin armas: aquí solo cuenta el paso de visibilidad.
 */
class CombatInfoTest {

    private final CombatEngine engine = new CombatEngine();
    private final CombatCatalog cat = catalog(List.of());

    private final BattleSide attacker = side(1L, SideRole.ATTACKER);
    private final BattleSide defender = side(2L, SideRole.DEFENDER);

    // casco, escudo, blindaje, firma, sensores (potencia), adquisición
    private final ShipClass fighter = sensed(sized(shipClass(1L, "FIGHTER", 20, 0, 0, 10, 200, 0.5), ShipSize.SMALL),
            SensorType.HIGH_FREQUENCY);
    private final ShipClass cruiser = sensed(sized(shipClass(2L, "CRUISER", 300, 0, 0, 50, 85, 0.5), ShipSize.MEDIUM),
            SensorType.LOW_FREQUENCY);
    private final ShipClass battleship = sensed(sized(shipClass(3L, "BATTLESHIP", 800, 0, 0, 100, 80, 0.5),
            ShipSize.LARGE), SensorType.LOW_FREQUENCY);
    private final ShipClass blind = sized(shipClass(4L, "BLIND", 100, 0, 0, 50, 0, 0.5), ShipSize.MEDIUM);

    // Las clases de prueba no tienen tipo de onda: se usa la larga (40).
    private static final double WAVE = 40;
    // Firma de detección de un grupo de 1 crucero de prueba (firma 50, mediano: referencia 5 naves).
    private static final double LONE_CRUISER = 50 * Math.sqrt(1.0 / 5);

    @Test
    void theInformationStartsAtTheFloorAndSettlesWhereGainMeetsLoss() {
        BattleStack observer = stack(10L, attacker, cruiser, 2, 5);           // 5 cruceros: la referencia (×1)
        BattleStack farBattleship = stack(21L, defender, battleship, 6, 1);   // línea a línea: 4 zonas
        double gain = InfoFormulas.passiveGain(85, 0.8, WAVE, 100, 4) * ships(5);

        CombatState st = state(1, List.of(observer, farBattleship), new ArrayList<>());
        engine.resolve(st, cat, new FixedRandom());
        assertEquals(InfoFormulas.nextInfo(InfoFormulas.INFO_FLOOR, gain, InfoFormulas.INFO_LOSS_RATE),
                row(st, attacker, farBattleship).getInfo(), 1e-9);
        assertEquals(0, row(st, attacker, farBattleship).getVisibilityLevel());

        for (int turn = 2; turn <= 100; turn++) {
            engine.resolve(state(turn, List.of(observer, farBattleship), st.visibilities()), cat, new FixedRandom());
        }
        double settled = InfoFormulas.equilibrium(gain, InfoFormulas.INFO_LOSS_RATE);
        assertEquals(settled, row(st, attacker, farBattleship).getInfo(), 1e-6);
        assertEquals(1, row(st, attacker, farBattleship).getVisibilityLevel());   // posición fijada: se le puede disparar
    }

    @Test
    void reconOnStationAddsItsGainOnItsZoneAndTheNextOne() {
        BattleStack recon = stack(10L, attacker, fighter, 5, 20);   // 20 cazas: eficacia 92 %
        onRecon(recon);
        BattleStack enemyFighter = stack(20L, defender, fighter, 5, 10);   // misma zona
        BattleStack enemyCruiser = stack(21L, defender, cruiser, 6, 1);    // zona siguiente hacia el enemigo
        List<BattleVisibility> rows = new ArrayList<>(List.of(
                existing(attacker, enemyFighter, InfoFormulas.INFO_FLOOR, 5),
                existing(attacker, enemyCruiser, InfoFormulas.INFO_FLOOR, 6)));

        CombatState t1 = state(1, List.of(recon, enemyFighter, enemyCruiser), rows);
        engine.resolve(t1, cat, new FixedRandom());

        double e = InfoFormulas.reconEfficiency(20);
        double fighterGain = InfoFormulas.passiveGain(200, 0.35, WAVE, 10, 0) * ships(20) + 40 * e;
        double cruiserGain = InfoFormulas.passiveGain(200, 0.35, WAVE, LONE_CRUISER, 1) * ships(20)
                + InfoFormulas.reconNextZoneGain(25, WAVE, LONE_CRUISER) * e;
        double loss = InfoFormulas.INFO_LOSS_RATE;
        assertEquals(InfoFormulas.nextInfo(10, fighterGain, loss), row(t1, attacker, enemyFighter).getInfo(), 1e-9);
        assertEquals(InfoFormulas.nextInfo(10, cruiserGain, loss), row(t1, attacker, enemyCruiser).getInfo(), 1e-9);

        CombatState t2 = state(2, List.of(recon, enemyFighter, enemyCruiser), t1.visibilities());
        engine.resolve(t2, cat, new FixedRandom());
        // dos turnos bastan para saberlo casi todo de los cazas de su zona, sin llegar a 100
        assertTrue(row(t2, attacker, enemyFighter).getInfo() > InfoFormulas.STATUS_INFO);
        assertTrue(row(t2, attacker, enemyFighter).getInfo() < InfoFormulas.INFO_MAX);
    }

    @Test
    void reconAlsoSweepsTheSecondZoneAheadAtHalfTheGain() {
        BattleStack recon = stack(10L, attacker, fighter, 5, 20);
        onRecon(recon);
        BattleStack farCruiser = stack(21L, defender, cruiser, 7, 1);   // dos zonas por delante
        BattleStack beyond = stack(22L, defender, cruiser, 8, 1);       // tres: fuera del barrido
        List<BattleVisibility> rows = new ArrayList<>(List.of(
                existing(attacker, farCruiser, InfoFormulas.INFO_FLOOR, 7),
                existing(attacker, beyond, InfoFormulas.INFO_FLOOR, 8)));

        CombatState st = state(1, List.of(recon, farCruiser, beyond), rows);
        engine.resolve(st, cat, new FixedRandom());

        double e = InfoFormulas.reconEfficiency(20);
        double gain = InfoFormulas.passiveGain(200, 0.35, WAVE, LONE_CRUISER, 2) * ships(20)
                + InfoFormulas.reconNextZoneGain(25, WAVE, LONE_CRUISER) * e * InfoFormulas.RECON_FAR_ZONE_FACTOR;
        assertEquals(InfoFormulas.nextInfo(10, gain, InfoFormulas.INFO_LOSS_RATE),
                row(st, attacker, farCruiser).getInfo(), 1e-9);
        assertEquals(InfoFormulas.nextInfo(10, InfoFormulas.passiveGain(200, 0.35, WAVE, LONE_CRUISER, 3) * ships(20),
                InfoFormulas.INFO_LOSS_RATE), row(st, attacker, beyond).getInfo(), 1e-9);
        assertTrue(row(st, attacker, beyond).getInfo() < row(st, attacker, farCruiser).getInfo());
    }

    @Test
    void withoutReconTheSameGroupOnlyGetsThePassiveGain() {
        BattleStack idle = stack(10L, attacker, fighter, 5, 2);
        BattleStack enemyFighter = stack(20L, defender, fighter, 5, 10);
        List<BattleVisibility> rows = new ArrayList<>(List.of(
                existing(attacker, enemyFighter, InfoFormulas.INFO_FLOOR, 5)));

        CombatState st = state(1, List.of(idle, enemyFighter), rows);
        engine.resolve(st, cat, new FixedRandom());

        assertEquals(InfoFormulas.nextInfo(10, InfoFormulas.passiveGain(200, 0.35, WAVE, 10, 0) * ships(2),
                InfoFormulas.INFO_LOSS_RATE), row(st, attacker, enemyFighter).getInfo(), 1e-9);
    }

    @Test
    void aSingleShipBarelyScouts() {
        assertEquals(0.118, InfoFormulas.reconEfficiency(1), 1e-3);
        assertEquals(0.465, InfoFormulas.reconEfficiency(5), 1e-3);
        assertEquals(0.713, InfoFormulas.reconEfficiency(10), 1e-3);
        assertEquals(0.918, InfoFormulas.reconEfficiency(20), 1e-3);
    }

    @Test
    void theGroupSignatureGrowsWithTheSquareRootOfItsShips() {
        assertEquals(Math.sqrt(0.1), InfoFormulas.groupSignatureFactor(ShipSize.SMALL, 1), 1e-9);
        assertEquals(1.0, InfoFormulas.groupSignatureFactor(ShipSize.SMALL, 10), 1e-9);
        assertEquals(2.0, InfoFormulas.groupSignatureFactor(ShipSize.SMALL, 40), 1e-9);
        assertEquals(1.0, InfoFormulas.groupSignatureFactor(ShipSize.MEDIUM, 5), 1e-9);
        assertEquals(Math.sqrt(0.5), InfoFormulas.groupSignatureFactor(ShipSize.LARGE, 1), 1e-9);
    }

    @Test
    void aBiggerGroupIsSpottedSooner() {
        BattleStack observer = stack(10L, attacker, cruiser, 4, 1);
        BattleStack few = stack(20L, defender, fighter, 6, 2);
        BattleStack many = stack(21L, defender, fighter, 6, 40);

        CombatState st = state(1, List.of(observer, few, many), new ArrayList<>());
        engine.resolve(st, cat, new FixedRandom());

        // misma clase y distancia: el grupo de 40 cazas (firma ×2) se ve más que el de 2 (×0,45)
        double gainMany = InfoFormulas.passiveGain(85, 0.8, WAVE, 10 * 2.0, 2) * ships(1);
        assertEquals(InfoFormulas.nextInfo(10, gainMany, InfoFormulas.INFO_LOSS_RATE), row(st, attacker, many).getInfo(),
                1e-9);
        assertTrue(row(st, attacker, many).getInfo() > row(st, attacker, few).getInfo());
    }

    @Test
    void informationIsGainedFasterTheCloserTheObserver() {
        assertEquals(7.0 / 3.0, InfoFormulas.proximityGain(0), 1e-9);
        assertEquals(1.47, InfoFormulas.proximityGain(1), 1e-9);
        assertEquals(1.0, InfoFormulas.proximityGain(2), 1e-9);
        assertEquals(1.0, InfoFormulas.proximityGain(6), 1e-9);
    }

    @Test
    void aRetreatingTargetLosesInformationBySize() {
        BattleStack observer = stack(10L, attacker, blind, 2, 1);          // sin sensores: sin ganancia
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

        // pierde según el tamaño y luego el 20 % del camino hacia el suelo (el observador no ve nada)
        double loss = InfoFormulas.INFO_LOSS_RATE;
        assertEquals(InfoFormulas.nextInfo(40, 0, loss), row(st, attacker, smallBack).getInfo(), 1e-9);
        assertEquals(InfoFormulas.nextInfo(90, 0, loss), row(st, attacker, largeBack).getInfo(), 1e-9);
        assertEquals(InfoFormulas.nextInfo(100, 0, loss), row(st, attacker, smallForward).getInfo(), 1e-9);   // avanzar no resta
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

        assertEquals(42.0, row(st, attacker, enemy).getInfo(), 1e-9);   // solo pierde: 50 - 0,2 × (50 - 10)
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

    /** Factor del número de naves del grupo observador (sin red de mando). */
    private static double ships(int n) {
        return InfoFormulas.observerShipsFactor(n, false);
    }
}
