package com.microgames.fallenempire.battle.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.BattleOrder;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.rules.ZoneNames;

class StatusLabelsTest {

    private static final ShipClass CRUISER = ViewFixtures.shipClass(1, "Crucero", ShipSize.MEDIUM, 4800, 100, 50);
    private static final OrderType ADVANCE = ViewFixtures.order(2, "Avance");

    private static BattleStack cruiser() {
        return ViewFixtures.stack(10, "CR-1", ViewFixtures.side(1, SideRole.ATTACKER), CRUISER, 4);
    }

    @Test
    void aGroupWaitingForOrdersIsInPosition() {
        BattleStack s = cruiser();
        assertEquals("position", StatusLabels.shownStatusKind(s, null, null));
        assertEquals("En posición", StatusLabels.shownStatusLabel(s, null, null));
        assertNull(StatusLabels.missionLabel(s));
    }

    @Test
    void aMissionShowsItsOrderAndPhase() {
        BattleStack s = cruiser();
        s.setStatus(StackStatus.ON_MISSION);
        s.setMissionOrder(ADVANCE);
        s.setMissionPhase(MissionPhase.OUTBOUND);
        s.setArrivesAtTurn(12);
        assertEquals("mission", StatusLabels.shownStatusKind(s, null, null));
        assertEquals("En misión: Avance", StatusLabels.shownStatusLabel(s, null, null));
        assertEquals("en camino, llega en la UT 12", StatusLabels.missionLabel(s));
    }

    @Test
    void returningWithoutAMissionIsAFallBackOrARetreat() {
        BattleStack s = cruiser();
        s.setMissionPhase(MissionPhase.RETURNING);
        s.setArrivesAtTurn(20);
        s.setStatus(StackStatus.ON_MISSION);
        assertEquals("fallback", StatusLabels.shownStatusKind(s, null, null));
        assertEquals("Replegándose", StatusLabels.shownStatusLabel(s, null, null));
        s.setStatus(StackStatus.IN_TRANSIT);
        assertEquals("retreat", StatusLabels.shownStatusKind(s, null, null));
        assertEquals("llega en la UT 20", StatusLabels.missionLabel(s));
        s.setMissionPhase(MissionPhase.CANCELLED);
        assertEquals("cancelled", StatusLabels.shownStatusKind(s, null, null));
    }

    @Test
    void aGivenOrderOrAReinforcementReplacesTheStatus() {
        BattleStack s = cruiser();
        BattleOrder given = new BattleOrder();
        given.setOrderType(ADVANCE);
        assertEquals("ordered", StatusLabels.shownStatusKind(s, given, null));
        assertEquals("Orden: Avance", StatusLabels.shownStatusLabel(s, given, null));
        assertEquals("Recibe refuerzos de CR-2", StatusLabels.shownStatusLabel(s, given, "Recibe refuerzos de CR-2"));
    }

    @Test
    void theGivenOrderNamesItsDestinationZone() {
        BattleStack s = cruiser();
        BattleOrder given = new BattleOrder();
        given.setOrderType(ADVANCE);
        given.setTargetZone(5);
        Map<Integer, String> zones = Map.of(5, "Frente enemigo (atacante)");
        assertEquals("Avance hacia " + ZoneNames.shortName("Frente enemigo (atacante)"),
                StatusLabels.givenOrderLabel(s, given, Map.of(), zones));
        assertEquals("Recibe refuerzos de CR-2",
                StatusLabels.givenOrderLabel(s, given, Map.of(10L, "Recibe refuerzos de CR-2"), zones));
        assertNull(StatusLabels.givenOrderLabel(s, null, Map.of(), zones));
    }

    @Test
    void theThrottleNoteWarnsWhenTheAfterburnersAreOn() {
        BattleStack s = cruiser();
        assertNull(StatusLabels.throttleNote(s));
        s.setAfterburners(true);
        assertEquals("Postquemadores encendidos: la marcha no cuenta hasta que los apagues o se acabe el combustible.",
                StatusLabels.throttleNote(s));
    }
}
