package com.microgames.fallenempire.battle.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.combat.TurnReport;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.maneuvers.ManeuverEvent;
import com.microgames.fallenempire.battle.services.TurnSummaryBuilder.GroupRow;
import com.microgames.fallenempire.battle.services.TurnSummaryBuilder.ResultLine;
import com.microgames.fallenempire.battle.services.TurnSummaryBuilder.SideTurnReport;
import com.microgames.fallenempire.battle.services.TurnSummaryBuilder.SlotInfo;
import com.microgames.fallenempire.battle.services.TurnSummaryBuilder.StackInfo;
import com.microgames.fallenempire.battle.services.TurnSummaryBuilder.WeaponLine;

/** El resumen de un turno en espejo: las mismas columnas para los grupos propios y los enemigos. */
class TurnSummaryBuilderTest {

    private static final int TURN = 5;

    // enemyInfo: lo que sabe de cada grupo el bando contrario (30 posición fijada: clase; 75 estado: naves)
    private static final Map<Long, StackInfo> STACKS = Map.of(
            1L, new StackInfo(SideRole.ATTACKER, "Crucero", "CR-1", "K11", 4, 40, null, List.of(
                    new SlotInfo(1, "MEDIUM_CANNON", 4, TURN + 2, TURN, 10L),           // disparó: recarga 1 t
                    new SlotInfo(2, "ARTILLERY", 4, TURN + 3, TURN - 1, 11L))),         // recargando 2 t
            2L, new StackInfo(SideRole.ATTACKER, "Caza ligero", "CL-2", "K22", 20, 10, null, List.of(
                    new SlotInfo(1, "AUTOCANNON", 4, TURN, null, null))),               // sin objetivo
            3L, new StackInfo(SideRole.ATTACKER, "Destructor", "DE-3", "K33", 6, 10, null, List.of(
                    new SlotInfo(2, "HEAVY_CANNON", 2, TURN + 1, TURN - 1, 11L))),        // recarga 1: no dispara este turno
            10L, new StackInfo(SideRole.DEFENDER, "Caza ligero", "CL-1", "K07", 20, 80, null, List.of()),
            11L, new StackInfo(SideRole.DEFENDER, "Destructor", "DE-2", "K41", 5, 10, null, List.of()));

    private static final BattleTurnLogData DATA = new BattleTurnLogData(TURN, 0,
            List.of(new BattleTurnLogData.OrderLine(2L, "ADVANCE", 50, "PLAYER", null, null)),
            List.of(new ManeuverEvent(ManeuverEvent.Type.ARRIVED, 2L, null)),
            new TurnReport(TURN,
                    List.of(new TurnReport.VolleyReport(1L, 10L, "MEDIUM_CANNON", 16, 0, 6, 330, 120, 200, 80),
                            new TurnReport.VolleyReport(10L, 2L, "LIGHT_MISSILE", 40, 12, 20, 1780, 300.2, 380, 50),
                            new TurnReport.VolleyReport(11L, 2L, "HEAVY_CANNON", 5, 0, 1, 144, 0, 30.4, 0)),
                    List.of(new TurnReport.StackLoss(2L, 3, 410.4, 300.2),
                            new TurnReport.StackLoss(10L, 20, 2400, 1200)),
                    List.of(10L), List.of(),
                    List.of(new TurnReport.SideStatus(SideRole.ATTACKER, 87.4, 0, 0, 27)),
                    null, null));

    private static final Map<String, String> ORDERS = Map.of("HOLD", "Mantener posición", "ADVANCE", "Avance");
    private static final Map<String, String> WEAPONS = Map.of("MEDIUM_CANNON", "Cañón medio",
            "ARTILLERY", "Artillería", "AUTOCANNON", "Autocañón", "LIGHT_MISSILE", "Misil ligero",
            "HEAVY_CANNON", "Cañón pesado");

    private static SideTurnReport attackerView() {
        return TurnSummaryBuilder.build(SideRole.ATTACKER, STACKS, ORDERS, WEAPONS, Set.of("LIGHT_MISSILE"), DATA);
    }

    @Test
    void ownGroupsListTheirClassShipsActionWeaponsAndResults() {
        SideTurnReport r = attackerView();
        assertEquals(3, r.groups().size());   // todos los propios, también los quietos

        GroupRow cruiser = r.groups().get(0);
        assertEquals("CR-1", cruiser.name());
        assertEquals("Crucero", cruiser.className());
        assertEquals("4 naves", cruiser.ships());
        assertEquals("Mantener posición", cruiser.action());   // sin orden: mantiene posición
        WeaponLine cannon = cruiser.weapons().get(0);
        assertEquals("Cañón medio", cannon.weapon());
        assertEquals(16, cannon.count());                       // 4 monturas x 4 naves
        assertEquals("FIRED", cannon.state());
        assertEquals("K07", cannon.target());
        assertEquals("Caza ligero", cannon.targetClass());      // se le tiene fijada la posición
        assertEquals(1, cannon.turnsToReady());
        assertEquals("RELOADING", cruiser.weapons().get(1).state());
        assertEquals(3, cruiser.weapons().get(1).turnsToReady());
        ResultLine hit = cruiser.results().get(0);
        assertEquals("K07", hit.target());
        assertEquals(120, hit.shield());
        assertEquals(80, hit.penetrated());
        assertEquals(200, hit.hull());
        assertTrue(hit.destroyed());

        GroupRow fighters = r.groups().get(1);
        assertEquals("Avance (50 %); llega a su destino", fighters.action());
        assertEquals("17 naves (−3)", fighters.ships());
        assertEquals("NO_TARGET", fighters.weapons().get(0).state());
        assertEquals(List.of("Misiles recibidos: 12 de 40 detenidos"), fighters.others());

        assertEquals("Moral 87 · 27 naves", r.fleet());
        assertNull(r.result());
    }

    @Test
    void theTurnAfterFiringAReloadingWeaponShowsAsReloadingNotIdle() {
        GroupRow destroyer = attackerView().groups().stream()
                .filter(g -> "DE-3".equals(g.name())).findFirst().orElseThrow();
        assertEquals("RELOADING", destroyer.weapons().get(0).state());
        assertEquals(1, destroyer.weapons().get(0).turnsToReady());   // lista el próximo turno
    }

    @Test
    void enemiesShowOnlyWhatIsKnownTheirFireAndResults() {
        SideTurnReport r = attackerView();
        assertEquals(2, r.enemies().size());

        GroupRow fighters = r.enemies().get(0);
        assertEquals("K07", fighters.name());
        assertEquals("Caza ligero", fighters.className());
        assertTrue(fighters.destroyed());
        assertNull(fighters.action());                           // sus órdenes no se ven
        assertEquals("Misil ligero", fighters.weapons().get(0).weapon());
        assertEquals("CL-2", fighters.weapons().get(0).target());
        assertEquals(300, fighters.results().get(0).shield());
        assertEquals(List.of("Misiles lanzados: 12 de 40 interceptados"), fighters.others());

        GroupRow destroyer = r.enemies().get(1);
        assertEquals("K41", destroyer.name());
        assertNull(destroyer.className());                       // sin la posición fijada
        assertNull(destroyer.ships());                           // sin su estado
        assertFalse(destroyer.destroyed());
    }

    @Test
    void theReportIsStoredAsJsonAndReadBack() {
        SideTurnReport r = TurnSummaryBuilder.build(SideRole.DEFENDER, STACKS, ORDERS, WEAPONS,
                Set.of("LIGHT_MISSILE"), DATA);
        assertEquals(r, TurnReportJson.read(TurnReportJson.write(r)));
        assertNull(TurnReportJson.read("Texto del formato antiguo."));
    }
}
