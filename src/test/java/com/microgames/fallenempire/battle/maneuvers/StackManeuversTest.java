package com.microgames.fallenempire.battle.maneuvers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.rules.BattleRules;

class StackManeuversTest {

    private final ZoneGeometry geometry = ZoneGeometry.of(0, 100, 100, 150, 200, 200, 150, 100, 100);

    private final ShipClass fighter = fighterClass();

    // nombre, zoneOffset, duración, cooldown, autoReturn
    private final OrderType assault = order("ASSAULT", 1, 1, 0, false);
    private final OrderType recon = order("RECON", 2, 3, 1, true);
    private final OrderType artillery = order("ARTILLERY_MISSION", 0, 2, 2, true);

    // ---------- Dividir y unir ----------

    @Test
    void splitDistributesShipsAndPoolsProportionally() {
        BattleStack parent = stack(2, 10);
        BattleStack child = StackManeuvers.split(parent, 3);

        assertEquals(3, child.getShipCount());
        assertEquals(300.0, child.getHullPool(), 1e-9);
        assertEquals(150.0, child.getShieldPool(), 1e-9);
        assertEquals(7, parent.getShipCount());
        assertEquals(700.0, parent.getHullPool(), 1e-9);
        assertEquals(350.0, parent.getShieldPool(), 1e-9);
        assertEquals(StackStatus.IN_POSITION, child.getStatus());
        assertEquals(2, child.getZoneIndex());
    }

    @Test
    void mergeAddsShipsAndKeepsTheLatestSlotReadyTurn() {
        BattleStack receptor = stack(2, 5);
        receptor.setSlot1ReadyAtTurn(3);
        BattleStack contributor = stack(2, 3);
        contributor.setSlot1ReadyAtTurn(7);

        StackManeuvers.merge(receptor, contributor);

        assertEquals(8, receptor.getShipCount());
        assertEquals(800.0, receptor.getHullPool(), 1e-9);
        assertEquals(7, receptor.getSlot1ReadyAtTurn());
    }

    // ---------- Misiones ----------

    @Test
    void assaultMovesOneZoneAndLeavesTheGroupFreeAtTheDestination() {
        BattleStack s = stack(2, 10);
        launch(s, assault, 5);                                   // turno 5, 1 turno de viaje
        assertEquals(StackStatus.IN_TRANSIT, s.getStatus());
        assertEquals(6, s.getArrivesAtTurn());

        assertEquals(MissionOutcome.Kind.ARRIVED, StackManeuvers.advance(s, 6).kind());
        assertEquals(3, s.getZoneIndex());
        assertEquals(StackStatus.ON_MISSION, s.getStatus());
        assertEquals(7, s.getReturnAtTurn());

        MissionOutcome end = StackManeuvers.advance(s, 7);       // autoReturn = false: se queda allí
        assertEquals(MissionOutcome.Kind.FINISHED, end.kind());
        assertEquals(assault, end.finishedOrder());
        assertEquals(3, s.getZoneIndex());
        assertEquals(StackStatus.IN_POSITION, s.getStatus());
        assertEquals(MissionPhase.NONE, s.getMissionPhase());
        assertNull(s.getMissionOrder());
    }

    @Test
    void reconGoesStaysAndComesBack() {
        BattleStack s = stack(2, 10);
        launch(s, recon, 5);                                     // 3 turnos de viaje -> llega al turno 8
        assertEquals(8, s.getArrivesAtTurn());

        // de la zona 2 a la 4 en 3 turnos: el turno de la orden en la 2, luego pasa por la 3
        assertEquals(2, StackManeuvers.zoneAt(s, 5));
        assertEquals(MissionOutcome.Kind.NONE, StackManeuvers.advance(s, 6).kind());
        assertEquals(3, StackManeuvers.zoneAt(s, 6));
        assertEquals(MissionOutcome.Kind.NONE, StackManeuvers.advance(s, 7).kind());
        assertEquals(3, StackManeuvers.zoneAt(s, 7));
        assertEquals(MissionOutcome.Kind.ARRIVED, StackManeuvers.advance(s, 8).kind());
        assertEquals(4, StackManeuvers.zoneAt(s, 8));
        assertEquals(4, s.getZoneIndex());
        assertEquals(11, s.getReturnAtTurn());                   // 3 turnos de estancia: 8, 9, 10

        assertEquals(MissionOutcome.Kind.NONE, StackManeuvers.advance(s, 9).kind());
        assertEquals(MissionOutcome.Kind.NONE, StackManeuvers.advance(s, 10).kind());
        assertEquals(MissionOutcome.Kind.RETURN_STARTED, StackManeuvers.advance(s, 11).kind());
        assertEquals(14, s.getArrivesAtTurn());

        MissionOutcome end = StackManeuvers.advance(s, 14);
        assertEquals(MissionOutcome.Kind.FINISHED, end.kind());
        assertEquals(recon, end.finishedOrder());                // el servicio aplicará su cooldown
        assertEquals(2, s.getZoneIndex());
        assertEquals(StackStatus.IN_POSITION, s.getStatus());
    }

    @Test
    void missionWithoutMovementStaysInPlaceForItsDuration() {
        BattleStack s = stack(3, 10);
        launch(s, artillery, 5);
        assertEquals(StackStatus.ON_MISSION, s.getStatus());     // empieza a actuar en el mismo turno
        assertEquals(7, s.getReturnAtTurn());

        assertEquals(MissionOutcome.Kind.NONE, StackManeuvers.advance(s, 6).kind());
        assertEquals(MissionOutcome.Kind.FINISHED, StackManeuvers.advance(s, 7).kind());
        assertEquals(3, s.getZoneIndex());
    }

    @Test
    void finishingNormallyReturnsToTheOrigin() {
        BattleStack s = stack(2, 10);
        launch(s, recon, 5);
        StackManeuvers.advance(s, 8);
        StackManeuvers.advance(s, 11);
        StackManeuvers.advance(s, 14);
        assertEquals(2, s.getZoneIndex());                       // el origen, no la zona anterior
    }

    @Test
    void cancellingFromTheDestinationFallsBackToTheZoneBeforeTheOriginAndGeneratesNoCooldown() {
        BattleStack s = stack(2, 10);
        launch(s, recon, 5);
        StackManeuvers.advance(s, 8);                            // ya en destino (zona 4)
        StackManeuvers.cancelMission(s, 9, geometry);

        assertEquals(MissionPhase.RETURNING, s.getMissionPhase());
        assertEquals(12, s.getArrivesAtTurn());                  // de la 4 a la 1: 450 unidades / 150 = 3 turnos
        assertNull(s.getMissionOrder());

        MissionOutcome end = StackManeuvers.advance(s, 12);
        assertEquals(MissionOutcome.Kind.FINISHED, end.kind());
        assertNull(end.finishedOrder());                         // sin orden -> sin cooldown
        assertEquals(1, s.getZoneIndex());                       // una zona por detrás del origen (2)
    }

    @Test
    void cancellingWhileTravellingCountsWhatWasTravelledPlusTheExtraZone() {
        BattleStack s = stack(2, 10);
        launch(s, recon, 5);                                     // llegaría al turno 8
        StackManeuvers.cancelMission(s, 6, geometry);            // lleva 1 turno + de la 2 a la 1 (1 turno)

        assertEquals(8, s.getArrivesAtTurn());
        StackManeuvers.advance(s, 7);
        assertEquals(StackStatus.IN_TRANSIT, s.getStatus());
        StackManeuvers.advance(s, 8);
        assertEquals(1, s.getZoneIndex());
        assertEquals(StackStatus.IN_POSITION, s.getStatus());
    }

    @Test
    void cancellingAMissionWithoutMovementAlsoFallsBackOneZone() {
        BattleStack s = stack(3, 10);
        launch(s, artillery, 5);
        StackManeuvers.cancelMission(s, 6, geometry);            // de la 3 a la 2: 150 / 150 = 1 turno

        assertEquals(7, s.getArrivesAtTurn());
        StackManeuvers.advance(s, 7);
        assertEquals(2, s.getZoneIndex());
    }

    @Test
    void cancellingInTheOwnReserveEndsTheMissionInPlace() {
        BattleStack s = stack(0, 10);
        launch(s, artillery, 5);
        StackManeuvers.cancelMission(s, 6, geometry);

        assertEquals(MissionPhase.NONE, s.getMissionPhase());
        assertEquals(StackStatus.IN_POSITION, s.getStatus());
        assertEquals(0, s.getZoneIndex());
    }

    @Test
    void theDefenderFallsBackTowardsHigherZones() {
        BattleStack s = stack(6, 10);
        s.getSide().setSideRole(SideRole.DEFENDER);
        launch(s, recon, 5);                                     // de la 6 a la 4
        StackManeuvers.advance(s, s.getArrivesAtTurn());
        StackManeuvers.cancelMission(s, 9, geometry);

        StackManeuvers.advance(s, s.getArrivesAtTurn());
        assertEquals(7, s.getZoneIndex());
    }

    @Test
    void aGroupDetectedOnItsWayBackWithdrawsToTheZoneBeforeItsOrigin() {
        BattleStack s = stack(2, 10);
        launch(s, recon, 5);
        StackManeuvers.advance(s, 8);
        StackManeuvers.advance(s, 11);                           // empieza la vuelta: de la 4 a la 2, llega al 14
        assertEquals(3, StackManeuvers.zoneAt(s, 12));

        StackManeuvers.cancelMission(s, 12, geometry);           // detectado de vuelta: se retira
        assertEquals(3, s.getZoneIndex());                       // parte de la zona por la que pasaba
        assertEquals(1, s.getOriginZone());                      // a la anterior a su origen (la 2)
        assertEquals(14, s.getArrivesAtTurn());                  // de la 3 a la 1: 250 / 150 = 2 turnos
        assertEquals(StackStatus.IN_TRANSIT, s.getStatus());
        assertNull(s.getMissionOrder());                         // la retirada no genera enfriamiento
    }

    // ---------- Repliegue desde la posición ----------

    @Test
    void retreatZonesGoFromTheZoneBehindToTheOwnReserve() {
        assertEquals(List.of(2, 1, 0), StackManeuvers.retreatZones(stack(3, 10)));
        assertEquals(List.of(), StackManeuvers.retreatZones(stack(0, 10)));
        BattleStack defender = stack(5, 10);
        defender.getSide().setSideRole(SideRole.DEFENDER);
        assertEquals(List.of(6, 7, 8), StackManeuvers.retreatZones(defender));
    }

    @Test
    void aGroupOnAMissionCanRetreatFromTheZoneBeforeItsOrigin() {
        BattleStack s = stack(2, 10);
        launch(s, recon, 5);
        StackManeuvers.advance(s, 8);                            // en destino (zona 4)
        assertEquals(List.of(1, 0), StackManeuvers.retreatZones(s));
    }

    @Test
    void aControlledRetreatFightsMovesSlowerAndEndsInTheChosenZone() {
        BattleStack s = stack(4, 10);                            // de la 4 a la 1: 450 unidades / (150 × 0,75) = 5 turnos
        StackManeuvers.retreat(s, 1, 5, geometry);

        assertEquals(MissionPhase.RETURNING, s.getMissionPhase());
        assertEquals(StackStatus.ON_MISSION, s.getStatus());     // sigue combatiendo, sin ventajas de tránsito
        assertNull(s.getMissionOrder());
        assertEquals(10, s.getArrivesAtTurn());
        assertEquals(4, StackManeuvers.zoneAt(s, 5));
        assertEquals(3, StackManeuvers.zoneAt(s, 6));
        assertEquals(2, StackManeuvers.zoneAt(s, 8));
        assertFalse(StackManeuvers.canCancelMission(s));

        StackManeuvers.advance(s, 10);
        assertEquals(1, s.getZoneIndex());
        assertEquals(StackStatus.IN_POSITION, s.getStatus());
    }

    @Test
    void cancellingToAFartherZoneTakesLonger() {
        BattleStack s = stack(2, 10);
        launch(s, recon, 5);
        StackManeuvers.advance(s, 8);                            // en destino (zona 4)
        StackManeuvers.cancelMission(s, 0, 9, geometry);         // de la 4 a la 0: 550 / 150 = 4 turnos, a toda velocidad

        assertEquals(StackStatus.IN_TRANSIT, s.getStatus());     // la retirada no dispara y tiene las ventajas del tránsito
        assertEquals(13, s.getArrivesAtTurn());
        StackManeuvers.advance(s, 13);
        assertEquals(0, s.getZoneIndex());
    }

    @Test
    void anOrderWithADestinationChoiceGoesToTheChosenZone() {
        OrderType scouting = order("RECON", 1, 2, 2, true);
        scouting.setMaxZoneOffset(2);
        BattleStack s = stack(3, 10);

        assertEquals(List.of(4, 5), StackManeuvers.missionDestinations(s, scouting));
        assertEquals(5, StackManeuvers.missionDestination(s, scouting, 5));
        assertEquals(4, StackManeuvers.missionDestination(s, scouting, null));   // sin elegir: 1 zona
        assertEquals(4, StackManeuvers.missionDestination(s, scouting, 7));      // fuera de rango: la de por defecto
        // cerca del final del campo solo quedan las zonas que existen
        assertEquals(List.of(8), StackManeuvers.missionDestinations(stack(7, 10), scouting));
        // una orden sin elección va siempre a su desplazamiento
        assertEquals(List.of(5), StackManeuvers.missionDestinations(s, recon));
        assertEquals(5, StackManeuvers.missionDestination(s, recon, 4));
    }

    // ---------- Ayudas ----------

    private void launch(BattleStack s, OrderType type, int currentTurn) {
        SideRole role = s.getSide().getSideRole();
        int destination = BattleRules.destinationZone(role, s.getZoneIndex(), type.getZoneOffset());
        int travel = type.getZoneOffset() == 0
                ? 0
                : geometry.travelTurns(s.getZoneIndex(), destination, s.getShipClass().getSpeed());
        StackManeuvers.startMission(s, type, destination, travel, currentTurn);
    }

    private BattleStack stack(int zone, int ships) {
        BattleSide side = new BattleSide();
        side.setSideRole(SideRole.ATTACKER);

        BattleStack s = new BattleStack();
        s.setSide(side);
        s.setShipClass(fighter);
        s.setZoneIndex(zone);
        s.setShipCount(ships);
        s.setHullPool(ships * 100.0);
        s.setShieldPool(ships * 50.0);
        return s;
    }

    private static ShipClass fighterClass() {
        ShipClass c = new ShipClass();
        c.setCode("LIGHT_FIGHTER");
        c.setSpeed(150);
        return c;
    }

    private static OrderType order(String code, int offset, int duration, int cooldown, boolean autoReturn) {
        OrderType t = new OrderType();
        t.setCode(code);
        t.setZoneOffset(offset);
        t.setDurationTurns(duration);
        t.setCooldownTurns(cooldown);
        t.setAutoReturn(autoReturn);
        return t;
    }
}
