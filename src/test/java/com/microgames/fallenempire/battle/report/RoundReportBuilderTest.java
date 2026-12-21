package com.microgames.fallenempire.battle.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.combat.TurnReport;
import com.microgames.fallenempire.battle.entities.BattleEndReason;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.maneuvers.ManeuverEvent;
import com.microgames.fallenempire.battle.objective.ObjectiveReport;
import com.microgames.fallenempire.battle.report.RoundReport.GroupCombat;
import com.microgames.fallenempire.battle.report.RoundReport.ReportItem;
import com.microgames.fallenempire.battle.services.BattleTurnLogData;

class RoundReportBuilderTest {

    private static final SideRole A = SideRole.ATTACKER;
    private static final SideRole D = SideRole.DEFENDER;
    private static final double SEEN_FULL = 100;
    private static final double SEEN_CONTACT = 25;
    private static final Map<String, String> WEAPONS = Map.of("CANNON", "Cañón", "MISSILE", "Misil ligero");

    private static ReportStack stack(long id, SideRole role, String name, int before, int after, double seen,
                                     double hull) {
        return new ReportStack(id, role, "Crucero", name, "K" + id, before, after, seen, null, 100, hull, 100,
                List.of(), List.of());
    }

    private static TurnReport combat(List<TurnReport.VolleyReport> volleys, BattleEndReason end, SideRole winner,
                                     ObjectiveReport objective) {
        return new TurnReport(1, volleys, List.of(), List.of(), List.of(), List.of(), List.of(), end, winner,
                List.of(), List.of(), objective);
    }

    private static TickInput tick(int turn, Map<Long, ReportStack> stacks, List<TurnReport.VolleyReport> volleys,
                                  List<ManeuverEvent> maneuvers, List<BattleTurnLogData.OrderLine> orders) {
        return new TickInput(turn, 1, stacks, orders, maneuvers, combat(volleys, null, null, null),
                Map.of("ADVANCE", "Avanzar"), WEAPONS, Set.of("MISSILE"));
    }

    @Test
    void balanceCuentaLoPropioYSoloLoConfirmadoDelEnemigo() {
        Map<Long, ReportStack> stacks = Map.of(
                1L, stack(1, A, "CR-1", 5, 3, SEEN_FULL, 0.4),     // propio: pierde 2, crítico
                10L, stack(10, D, "X", 4, 2, SEEN_FULL, 0.8),      // enemigo evaluado: cuenta
                11L, stack(11, D, "Y", 4, 0, SEEN_CONTACT, 0));    // enemigo solo con contacto: grupo sí, naves no
        RoundReport r = RoundReportBuilder.add(null, RoundReport.Carry.EMPTY,
                tick(1, stacks, List.of(), List.of(), List.of()), A, null);

        assertEquals(2, r.own().shipsDestroyed());
        assertEquals(200, r.own().valueDestroyed());
        assertEquals(3, r.own().shipsCritical());
        assertEquals(2, r.enemy().shipsDestroyed());
        assertEquals(1, r.enemy().groupsDestroyed());
        assertEquals(2, r.enemy().shipsDamaged());
        assertEquals(40, r.ownTotals().percentLost());   // 200 de 500
    }

    @Test
    void primeraBajaYGrupoAniquiladoSonHechosClave() {
        Map<Long, ReportStack> stacks = Map.of(1L, stack(1, A, "CR-1", 2, 0, SEEN_FULL, 0));
        RoundReport r = RoundReportBuilder.add(null, RoundReport.Carry.EMPTY,
                tick(7, stacks, List.of(), List.of(), List.of()), A, null);

        List<String> texts = r.facts().stream().map(f -> f.item().text()).toList();
        assertTrue(texts.get(0).startsWith("Primera baja"));
        assertTrue(texts.get(1).contains("CR-1"));
        assertEquals(7, r.facts().get(0).turn());

        // en el UT siguiente ya no es la primera baja
        Map<Long, ReportStack> later = Map.of(2L, stack(2, A, "CR-2", 3, 2, SEEN_FULL, 1));
        RoundReport r2 = RoundReportBuilder.add(r, null, tick(8, later, List.of(), List.of(), List.of()), A, null);
        assertTrue(r2.uts().stream().filter(u -> u.turn() == 8).flatMap(u -> u.facts().stream())
                .noneMatch(f -> f.text().startsWith("Primera baja")));
        assertEquals(3, r2.ownTotals().shipsDestroyed());
    }

    @Test
    void unAvisoSaleEnSuUtYSigueVigenteEnLaRonda() {
        Map<Long, ReportStack> stacks = Map.of(1L, stack(1, A, "CR-1", 5, 5, SEEN_FULL, 0.3));
        RoundReport r1 = RoundReportBuilder.add(null, RoundReport.Carry.EMPTY,
                tick(1, stacks, List.of(), List.of(), List.of()), A, null);
        RoundReport r2 = RoundReportBuilder.add(r1, null, tick(2, stacks, List.of(), List.of(), List.of()), A, null);

        assertEquals(1, r2.uts().size());                          // solo en el UT en que aparece
        assertEquals(1, r2.uts().get(0).warnings().size());
        assertEquals(1, r2.activeWarnings().size());               // y sigue en la ronda mientras dura
        assertEquals(WarningsSection.CRITICAL, r2.activeWarnings().get(0).kind());

        // pasa de ronda: no se repite como nuevo
        RoundReport next = RoundReportBuilder.add(null, r2.carry(), tick(61, stacks, List.of(), List.of(), List.of()),
                A, null);
        assertTrue(next.uts().isEmpty());
        assertEquals(1, next.activeWarnings().size());
    }

    @Test
    void avisosDeMunicionYCombustible() {
        ReportStack s = new ReportStack(1L, A, "Caza", "CL-1", "K1", 4, 4, 0, null, 10, 1, 0,
                List.of("MISSILE"), List.of("CANNON"));
        List<ReportItem> w = WarningsSection.current(tick(1, Map.of(1L, s), List.of(), List.of(), List.of()), A);
        assertEquals(3, w.size());
        assertTrue(w.get(0).text().contains("sin munición de Cañón"));
        assertTrue(w.get(1).text().contains("reserva de Misil ligero vacía"));
        assertTrue(w.get(2).text().contains("sin combustible"));
    }

    @Test
    void elCombateSeAgrupaPorBlancoYArma() {
        Map<Long, ReportStack> stacks = Map.of(
                1L, stack(1, A, "CR-1", 5, 5, SEEN_FULL, 1),
                10L, stack(10, D, "X", 4, 4, SEEN_FULL, 1));
        TurnReport.VolleyReport cannon = new TurnReport.VolleyReport(1L, 10L, "CANNON", 10, 0, 4, 400, 100, 150, 20,
                30, 0);
        TurnReport.VolleyReport missile = new TurnReport.VolleyReport(10L, 1L, "MISSILE", 6, 4, 2, 200, 50, 60, 10,
                5, 1);
        RoundReport r1 = RoundReportBuilder.add(null, RoundReport.Carry.EMPTY,
                tick(1, stacks, List.of(cannon, missile), List.of(), List.of()), A, null);
        RoundReport r2 = RoundReportBuilder.add(r1, null, tick(2, stacks, List.of(cannon), List.of(), List.of()), A,
                null);

        GroupCombat g = r2.combat().get(0);
        assertEquals("CR-1", g.name());
        assertEquals(1, g.fired().size());                       // dos UT, mismo blanco y arma: una línea
        assertEquals(20, g.fired().get(0).shots());
        assertEquals(8, g.fired().get(0).hits());
        assertEquals(60, g.fired().get(0).armor());
        assertEquals("K10", g.fired().get(0).other());
        assertEquals(500, g.damageDealt());
        assertEquals(25, g.efficiency());
        assertEquals(110, g.damageReceived());
        assertEquals(6, g.missilesIn().launched());
        assertEquals(3, g.missilesIn().shotDown());
        assertEquals(1, g.missilesIn().flared());
        assertEquals(2, g.missilesIn().hits());
    }

    @Test
    void elEnemigoSinContactoEsDesconocido() {
        Map<Long, ReportStack> stacks = Map.of(
                1L, stack(1, A, "CR-1", 5, 5, SEEN_FULL, 1),
                10L, stack(10, D, "X", 4, 4, 0, 1));
        TurnReport.VolleyReport v = new TurnReport.VolleyReport(10L, 1L, "CANNON", 2, 0, 1, 50, 10, 20, 0);
        RoundReport r = RoundReportBuilder.add(null, RoundReport.Carry.EMPTY,
                tick(1, stacks, List.of(v), List.of(), List.of()), A, null);
        assertEquals("Desconocido", r.combat().get(0).received().get(0).other());
        assertNull(r.combat().get(0).received().get(0).otherClass());
    }

    @Test
    void misionesYOrdenes() {
        Map<Long, ReportStack> stacks = Map.of(1L, new ReportStack(1L, A, "Caza", "CL-1", "K1", 4, 4, 0,
                "Reconocimiento", 10, 1, 100, List.of(), List.of()));
        List<ManeuverEvent> maneuvers = List.of(new ManeuverEvent(ManeuverEvent.Type.MISSION_FAILED, 1L, null));
        List<BattleTurnLogData.OrderLine> orders = List.of(
                new BattleTurnLogData.OrderLine(1L, "ADVANCE", 50, "PLAYER", null, null),
                new BattleTurnLogData.OrderLine(1L, "HOLD", 100, "FALLBACK", "LOW_FUEL", null),
                new BattleTurnLogData.OrderLine(1L, "HOLD", 100, "DEFAULT", null, null));
        RoundReport r = RoundReportBuilder.add(null, RoundReport.Carry.EMPTY, tick(3, stacks, List.of(), maneuvers,
                orders), A, null);

        assertEquals("Fallida", r.missions().get(0).outcome());
        assertEquals("Reconocimiento", r.missions().get(0).mission());
        assertEquals(4, r.own().shipsRetreated());
        assertEquals(2, r.orders().size());                       // la predeterminada no sale
        assertEquals("Avanzar (50 %)", r.orders().get(0).order());
        assertTrue(r.orders().get(1).rejected().contains("combustible"));
        assertTrue(r.facts().stream().anyMatch(f -> f.item().kind().equals(MissionsSection.FAIL)));
    }

    @Test
    void objetivoMoralYFinal() {
        ObjectiveReport o = new ObjectiveReport(4, 0, 0, D, D, D, A, 3, 97, 100);
        TickInput in = new TickInput(5, 1, Map.of(), List.of(), List.of(),
                combat(List.of(), BattleEndReason.MORALE, D, o), Map.of(), Map.of(), Set.of());
        RoundReport r = RoundReportBuilder.add(null, RoundReport.Carry.EMPTY, in, A, "Tierra de nadie");

        assertEquals(3, r.own().moraleLost());
        List<String> texts = r.facts().stream().map(f -> f.item().text()).toList();
        assertTrue(texts.contains("El enemigo toma el control de Tierra de nadie."));
        assertTrue(r.result().endsWith("derrota."));
    }

    @Test
    void jsonDeIdaYVueltaYFormatoAntiguo() {
        Map<Long, ReportStack> stacks = Map.of(1L, stack(1, A, "CR-1", 5, 3, SEEN_FULL, 0.4));
        RoundReport r = RoundReportBuilder.add(null, RoundReport.Carry.EMPTY,
                tick(1, stacks, List.of(), List.of(), List.of()), A, null);
        assertEquals(r, RoundReportJson.read(RoundReportJson.write(r)));
        assertNull(RoundReportJson.read("{\"groups\":[],\"enemies\":[]}"));
        assertNull(RoundReportJson.read("Texto del formato antiguo."));
    }

    @Test
    void utDentroDeLaRonda() {
        assertEquals("UT 1", RoundReport.utLabel(1));
        assertEquals("UT 60", RoundReport.utLabel(60));
        assertEquals("UT 1", RoundReport.utLabel(61));
    }
}
