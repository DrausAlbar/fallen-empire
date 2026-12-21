package com.microgames.fallenempire.battle.maneuvers;

import com.microgames.fallenempire.battle.rules.ZoneGeometry;
import com.microgames.fallenempire.battle.missions.common.MissionOutcome;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.MovementMode;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.rules.BattleRules;

class AdvanceOrderTest {

    private final ZoneGeometry geometry = ZoneGeometry.of(0, 100, 100, 150, 200, 200, 150, 100, 100);
    private final OrderType advance = advanceOrder();

    @Test
    void anAdvancingGroupKeepsFightingAndCountsAtItsOriginUntilItArrives() {
        BattleStack s = stack(2, 150);
        launch(s, 5);

        assertEquals(MissionPhase.OUTBOUND, s.getMissionPhase());
        assertEquals(StackStatus.ON_MISSION, s.getStatus());      // no IN_TRANSIT: el motor lo deja disparar
        assertEquals(2, s.getZoneIndex());                        // sigue en su zona de origen
        assertEquals(6, s.getArrivesAtTurn());
    }

    @Test
    void theGroupIsFreeAtTheDestinationAsSoonAsItArrives() {
        BattleStack s = stack(2, 150);
        launch(s, 5);

        MissionOutcome end = MissionLifecycle.advance(s, 6);

        assertEquals(MissionOutcome.Kind.FINISHED, end.kind());
        assertEquals(advance, end.finishedOrder());               // sin cooldown: el servicio no anota ninguno
        assertEquals(3, s.getZoneIndex());
        assertEquals(StackStatus.IN_POSITION, s.getStatus());
        assertEquals(MissionPhase.NONE, s.getMissionPhase());
        assertNull(s.getMissionOrder());
    }

    @Test
    void travelTimeFollowsSpeedAndDistance() {
        BattleStack slow = stack(2, 40);                          // 150 / 40 = 3,75 -> 4 turnos
        launch(slow, 5);
        assertEquals(9, slow.getArrivesAtTurn());

        for (int next = 6; next <= 8; next++) {
            assertEquals(MissionOutcome.Kind.NONE, MissionLifecycle.advance(slow, next).kind());
            assertEquals(2, slow.getZoneIndex());
        }
        assertEquals(MissionOutcome.Kind.FINISHED, MissionLifecycle.advance(slow, 9).kind());
        assertEquals(3, slow.getZoneIndex());
    }

    @Test
    void aSlowAdvanceChangesZoneHalfwayThroughTheTrip() {
        BattleStack slow = stack(2, 40);                          // 4 turnos de viaje: turnos 5, 6, 7 y 8
        launch(slow, 5);
        assertEquals(2, Movement.zoneAt(slow, 5));          // turno de la orden: aún en el origen
        assertEquals(2, Movement.zoneAt(slow, 6));          // 1/4 del viaje
        assertEquals(3, Movement.zoneAt(slow, 7));          // mitad del viaje: ya cuenta en la zona nueva
        assertEquals(3, Movement.zoneAt(slow, 8));

        BattleStack fast = stack(2, 150);                          // 1 turno: combate en el origen y llega
        launch(fast, 5);
        assertEquals(2, Movement.zoneAt(fast, 5));
        MissionLifecycle.advance(fast, 6);
        assertEquals(3, Movement.zoneAt(fast, 6));
    }

    @Test
    void itsModifiersLastExactlyWhileTheGroupIsMoving() {
        // viaje de 4 turnos lanzado en el 5: ida en los turnos 5, 6, 7 y 8; llega al empezar el 9
        assertEquals(8, MissionLifecycle.missionLastTurn(advance, 4, 5));
        assertEquals(5, MissionLifecycle.missionLastTurn(advance, 1, 5));
    }

    @Test
    void aGroupCanAdvanceUpToTheEnemyReserve() {
        assertEquals(8, BattleRules.destinationZone(SideRole.ATTACKER, 7, advance.getZoneOffset()));
        assertTrue(BattleRules.isValidZone(8));
        assertEquals(false, BattleRules.isValidZone(BattleRules.destinationZone(SideRole.ATTACKER, 8, advance.getZoneOffset())));
    }

    // ---------- Ayudas ----------

    private void launch(BattleStack s, int currentTurn) {
        SideRole role = s.getSide().getSideRole();
        int destination = BattleRules.destinationZone(role, s.getZoneIndex(), advance.getZoneOffset());
        int travel = geometry.travelTurns(s.getZoneIndex(), destination, s.getShipClass().getSpeed());
        MissionLifecycle.startMission(s, advance, destination, travel, currentTurn);
    }

    private static BattleStack stack(int zone, int speed) {
        BattleSide side = new BattleSide();
        side.setSideRole(SideRole.ATTACKER);

        ShipClass c = new ShipClass();
        c.setCode("TEST");
        c.setSpeed(speed);

        BattleStack s = new BattleStack();
        s.setSide(side);
        s.setShipClass(c);
        s.setZoneIndex(zone);
        s.setShipCount(10);
        s.setHullPool(1000);
        s.setShieldPool(500);
        return s;
    }

    private static OrderType advanceOrder() {
        OrderType t = new OrderType();
        t.setCode("ADVANCE");
        t.setMovementMode(MovementMode.ADVANCE);
        t.setZoneOffset(1);
        t.setDurationTurns(0);
        t.setCooldownTurns(0);
        t.setAutoReturn(false);
        return t;
    }
}
