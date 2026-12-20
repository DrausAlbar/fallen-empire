package com.microgames.fallenempire.battle.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.services.TurnSummaryBuilder.GroupRow;
import com.microgames.fallenempire.battle.services.TurnSummaryBuilder.ResultLine;
import com.microgames.fallenempire.battle.services.TurnSummaryBuilder.SideTurnReport;
import com.microgames.fallenempire.battle.services.TurnSummaryBuilder.WeaponLine;

/** El informe de una ronda suma los de sus ticks. */
class RoundReportMergeTest {

    private static GroupRow row(String ships, long hits, long hull, String other) {
        return new GroupRow("CR-1", "Crucero", ships, false, "Mantener posición",
                List.of(new WeaponLine("Artillería", 4, "FIRED", "K07", null, 2, hits)),
                List.of(new ResultLine("K07", null, hits, 8, 10, 2, hull, false)),
                List.of(other));
    }

    @Test
    void sumsDamageAndMissilesAndKeepsTheLatestState() {
        SideTurnReport a = new SideTurnReport(List.of(row("5 naves", 3, 100, "Misiles recibidos: 1 de 2 detenidos")),
                List.of(), "flota 1", null);
        SideTurnReport b = new SideTurnReport(List.of(row("4 naves (−1)", 2, 50, "Misiles recibidos: 2 de 3 detenidos")),
                List.of(), "flota 2", null);
        SideTurnReport m = TurnSummaryBuilder.merge(a, b);
        GroupRow g = m.groups().get(0);
        assertEquals("4 naves (−1)", g.ships());
        assertEquals(5, g.weapons().get(0).hits());
        assertEquals(150, g.results().get(0).hull());
        assertEquals(16, g.results().get(0).shots());
        assertEquals(List.of("Misiles recibidos: 3 de 5 detenidos"), g.others());
        assertEquals("Mantener posición", g.action());
        assertEquals("flota 2", m.fleet());
    }

    @Test
    void groupsThatAppearLaterAreAdded() {
        SideTurnReport a = new SideTurnReport(List.of(), List.of(), null, null);
        SideTurnReport b = new SideTurnReport(List.of(row("5 naves", 1, 10, "x")), List.of(), null, null);
        assertTrue(TurnSummaryBuilder.merge(a, b).groups().size() == 1);
        assertEquals(b, TurnSummaryBuilder.merge(null, b));
    }
}
