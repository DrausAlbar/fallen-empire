package com.microgames.fallenempire.battle.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.objective.ObjectiveReport;
import com.microgames.fallenempire.battle.services.TurnSummaryBuilder.SideTurnReport;

/** Lo ocurrido con el objetivo en el informe de la ronda, contado para cada bando. */
class ObjectiveEventsTest {

    private static final String ZONE = "Tierra de nadie";

    private static final ObjectiveReport TAKEN_AND_DRAINED = new ObjectiveReport(4, 300, 0, SideRole.ATTACKER,
            SideRole.ATTACKER, SideRole.ATTACKER, SideRole.DEFENDER, 10, 100, 70);

    @Test
    void eachSideReadsItFromItsSide() {
        assertEquals(List.of("Tomas el control de Tierra de nadie.",
                        "El enemigo pierde 10 de moral por tu control de Tierra de nadie (le queda 70)."),
                TurnSummaryBuilder.objectiveEvents(SideRole.ATTACKER, TAKEN_AND_DRAINED, ZONE));
        assertEquals(List.of("El enemigo toma el control de Tierra de nadie.",
                        "Pierdes 10 de moral por el control enemigo de Tierra de nadie (te queda 70)."),
                TurnSummaryBuilder.objectiveEvents(SideRole.DEFENDER, TAKEN_AND_DRAINED, ZONE));
    }

    @Test
    void nothingHappenedMeansNoEvents() {
        ObjectiveReport quiet = new ObjectiveReport(4, 0, 0, null, null, null, null, 0, 100, 100);
        assertTrue(TurnSummaryBuilder.objectiveEvents(SideRole.ATTACKER, quiet, ZONE).isEmpty());
        assertTrue(TurnSummaryBuilder.objectiveEvents(SideRole.ATTACKER, null, ZONE).isEmpty());
    }

    @Test
    void theRoundReportKeepsTheEventsOfAllItsTicksAndOldReportsReadEmpty() {
        SideTurnReport a = new SideTurnReport(List.of(), List.of(), null, null, List.of("uno"));
        SideTurnReport b = new SideTurnReport(List.of(), List.of(), null, null, List.of("dos"));

        assertEquals(List.of("uno", "dos"), TurnSummaryBuilder.merge(a, b).events());
        assertTrue(TurnReportJson.read("{\"groups\":[],\"enemies\":[]}").events().isEmpty());
    }
}
