package com.microgames.fallenempire.battle.maneuvers;

import com.microgames.fallenempire.battle.rules.ZoneGeometry;
import com.microgames.fallenempire.battle.missions.common.MissionOutcome;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import com.microgames.fallenempire.battle.missions.common.Retreat;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import com.microgames.fallenempire.battle.orders.SplitMerge;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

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

class MissionLifecycleTest {

    private final ZoneGeometry geometry = ZoneGeometry.of(0, 100, 100, 150, 200, 200, 150, 100, 100);

    private final ShipClass fighter = fighterClass();

    // nombre, zoneOffset, duración, cooldown, autoReturn
    private final OrderType assault = order("ASSAULT", 1, 1, 0, false);
    private final OrderType recon = order("RECON", 2, 3, 1, true);
    private final OrderType standing = order("STANDING_MISSION", 0, 2, 2, true);

    // ---------- Dividir y unir ----------

    @Test
    void splitDistributesShipsAndPoolsProportionally() {
        BattleStack parent = stack(2, 10);
        BattleStack child = SplitMerge.split(parent, 3);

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
    void theSplitPartKeepsTheChosenThrottleAndAMergeKeepsTheReceivers() {
        BattleStack parent = stack(2, 10);
        parent.setThrottle(50);
        BattleStack child = SplitMerge.split(parent, 4);
        assertEquals(50, child.getThrottle());

        BattleStack receptor = stack(2, 5);
        receptor.setThrottle(100);
        SplitMerge.merge(receptor, child);
        assertEquals(100, receptor.getThrottle());
    }

    @Test
    void theSplitPartKeepsTheFuelAndAMergeAveragesIt() {
        BattleStack parent = stack(2, 10);
        parent.setFuel(40);
        BattleStack child = SplitMerge.split(parent, 4);
        assertEquals(40, child.getFuel(), 1e-9);

        BattleStack receptor = stack(2, 6);   // 6 naves al 100 % y 4 al 40 %
        SplitMerge.merge(receptor, child);
        assertEquals(76, receptor.getFuel(), 1e-9);
    }

    @Test
    void mergeAddsShipsAndKeepsTheLatestSlotReadyTurn() {
        BattleStack receptor = stack(2, 5);
        receptor.setSlot1ReadyAtTurn(3);
        BattleStack contributor = stack(2, 3);
        contributor.setSlot1ReadyAtTurn(7);

        SplitMerge.merge(receptor, contributor);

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

        assertEquals(MissionOutcome.Kind.ARRIVED, MissionLifecycle.advance(s, 6).kind());
        assertEquals(3, s.getZoneIndex());
        assertEquals(StackStatus.ON_MISSION, s.getStatus());
        assertEquals(7, s.getReturnAtTurn());

        MissionOutcome end = MissionLifecycle.advance(s, 7);       // autoReturn = false: se queda allí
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
        assertEquals(2, Movement.zoneAt(s, 5));
        assertEquals(MissionOutcome.Kind.NONE, MissionLifecycle.advance(s, 6).kind());
        assertEquals(3, Movement.zoneAt(s, 6));
        assertEquals(MissionOutcome.Kind.NONE, MissionLifecycle.advance(s, 7).kind());
        assertEquals(4, Movement.zoneAt(s, 7));                // eje real: Tierra de nadie empieza en 1250
        assertEquals(MissionOutcome.Kind.ARRIVED, MissionLifecycle.advance(s, 8).kind());
        assertEquals(4, Movement.zoneAt(s, 8));
        assertEquals(4, s.getZoneIndex());
        assertEquals(11, s.getReturnAtTurn());                   // 3 turnos de estancia: 8, 9, 10

        assertEquals(MissionOutcome.Kind.NONE, MissionLifecycle.advance(s, 9).kind());
        assertEquals(MissionOutcome.Kind.NONE, MissionLifecycle.advance(s, 10).kind());
        assertEquals(MissionOutcome.Kind.RETURN_STARTED, MissionLifecycle.advance(s, 11).kind());
        assertEquals(14, s.getArrivesAtTurn());

        MissionOutcome end = MissionLifecycle.advance(s, 14);
        assertEquals(MissionOutcome.Kind.FINISHED, end.kind());
        assertEquals(recon, end.finishedOrder());                // el servicio aplicará su cooldown
        assertEquals(2, s.getZoneIndex());
        assertEquals(StackStatus.IN_POSITION, s.getStatus());
    }

    @Test
    void missionWithoutMovementStaysInPlaceForItsDuration() {
        BattleStack s = stack(3, 10);
        launch(s, standing, 5);
        assertEquals(StackStatus.ON_MISSION, s.getStatus());     // empieza a actuar en el mismo turno
        assertEquals(7, s.getReturnAtTurn());

        assertEquals(MissionOutcome.Kind.NONE, MissionLifecycle.advance(s, 6).kind());
        assertEquals(MissionOutcome.Kind.FINISHED, MissionLifecycle.advance(s, 7).kind());
        assertEquals(3, s.getZoneIndex());
    }

    @Test
    void finishingNormallyReturnsToTheOrigin() {
        BattleStack s = stack(2, 10);
        launch(s, recon, 5);
        MissionLifecycle.advance(s, 8);
        MissionLifecycle.advance(s, 11);
        MissionLifecycle.advance(s, 14);
        assertEquals(2, s.getZoneIndex());                       // el origen, no la zona anterior
    }

    @Test
    void cancellingFromTheDestinationFallsBackToTheZoneBeforeTheOriginAndGeneratesNoCooldown() {
        BattleStack s = stack(2, 10);
        launch(s, recon, 5);
        MissionLifecycle.advance(s, 8);                            // ya en destino (zona 4)
        Retreat.cancelMission(s, 9, geometry);

        assertEquals(MissionPhase.RETURNING, s.getMissionPhase());
        assertEquals(11, s.getArrivesAtTurn());                  // de la 4 a la 1: 450 unidades / (150 × 1,5) = 2 turnos
        assertNull(s.getMissionOrder());

        MissionOutcome end = MissionLifecycle.advance(s, 12);
        assertEquals(MissionOutcome.Kind.FINISHED, end.kind());
        assertNull(end.finishedOrder());                         // sin orden -> sin cooldown
        assertEquals(1, s.getZoneIndex());                       // una zona por detrás del origen (2)
    }

    @Test
    void cancellingWhileTravellingGoesStraightFromWhereItIs() {
        BattleStack s = stack(2, 10);
        launch(s, recon, 5);                                     // llegaría al turno 8
        Retreat.cancelMission(s, 6, geometry);            // en línea recta desde donde está hasta la 1

        assertEquals(7, s.getArrivesAtTurn());
        assertEquals(StackStatus.IN_TRANSIT, s.getStatus());
        MissionLifecycle.advance(s, 7);
        assertEquals(1, s.getZoneIndex());
        assertEquals(StackStatus.IN_POSITION, s.getStatus());
    }

    @Test
    void cancellingAMissionWithoutMovementAlsoFallsBackOneZone() {
        BattleStack s = stack(3, 10);
        launch(s, standing, 5);
        Retreat.cancelMission(s, 6, geometry);            // de la 3 a la 2: 150 / 150 = 1 turno

        assertEquals(7, s.getArrivesAtTurn());
        MissionLifecycle.advance(s, 7);
        assertEquals(2, s.getZoneIndex());
    }

    @Test
    void cancellingInTheOwnReserveEndsTheMissionInPlace() {
        BattleStack s = stack(0, 10);
        launch(s, standing, 5);
        Retreat.cancelMission(s, 6, geometry);

        assertEquals(MissionPhase.NONE, s.getMissionPhase());
        assertEquals(StackStatus.IN_POSITION, s.getStatus());
        assertEquals(0, s.getZoneIndex());
    }

    @Test
    void theDefenderFallsBackTowardsHigherZones() {
        BattleStack s = stack(6, 10);
        s.getSide().setSideRole(SideRole.DEFENDER);
        launch(s, recon, 5);                                     // de la 6 a la 4
        MissionLifecycle.advance(s, s.getArrivesAtTurn());
        Retreat.cancelMission(s, 9, geometry);

        MissionLifecycle.advance(s, s.getArrivesAtTurn());
        assertEquals(7, s.getZoneIndex());
    }

    @Test
    void aGroupDetectedOnItsWayBackWithdrawsToTheZoneBeforeItsOrigin() {
        BattleStack s = stack(2, 10);
        launch(s, recon, 5);
        MissionLifecycle.advance(s, 8);
        MissionLifecycle.advance(s, 11);                           // empieza la vuelta: de la 4 a la 2, llega al 14
        assertEquals(4, Movement.zoneAt(s, 12));          // eje real: aún en Tierra de nadie (desde 1250)

        Retreat.cancelMission(s, 12, geometry);           // detectado de vuelta: se retira
        assertEquals(3, s.getZoneIndex());                       // parte de la zona por la que pasaba
        assertEquals(1, s.getOriginZone());                      // a la anterior a su origen (la 2)
        assertEquals(14, s.getArrivesAtTurn());                  // de la 3 a la 1: 250 / 150 = 2 turnos
        assertEquals(StackStatus.IN_TRANSIT, s.getStatus());
        assertNull(s.getMissionOrder());                         // la retirada no genera enfriamiento
    }

    // ---------- Repliegue desde la posición ----------

    @Test
    void retreatZonesGoFromTheZoneBehindToTheOwnReserve() {
        assertEquals(List.of(2, 1, 0), Retreat.retreatZones(stack(3, 10)));
        assertEquals(List.of(), Retreat.retreatZones(stack(0, 10)));
        BattleStack defender = stack(5, 10);
        defender.getSide().setSideRole(SideRole.DEFENDER);
        assertEquals(List.of(6, 7, 8), Retreat.retreatZones(defender));
    }

    @Test
    void aGroupOnAMissionCanRetreatFromTheZoneBeforeItsOrigin() {
        BattleStack s = stack(2, 10);
        launch(s, recon, 5);
        MissionLifecycle.advance(s, 8);                            // en destino (zona 4)
        assertEquals(List.of(1, 0), Retreat.retreatZones(s));
    }

    @Test
    void aControlledRetreatFightsAtNormalSpeedAndEndsInTheChosenZone() {
        BattleStack s = stack(4, 10);                            // de la 4 a la 1: 450 unidades / 150 = 3 turnos
        s.setThrottle(100);                                      // al 100 %, la velocidad de la clase
        Retreat.retreat(s, 1, 5, geometry);

        assertEquals(MissionPhase.RETURNING, s.getMissionPhase());
        assertEquals(StackStatus.ON_MISSION, s.getStatus());     // sigue combatiendo, sin ventajas de tránsito
        assertNull(s.getMissionOrder());
        assertEquals(8, s.getArrivesAtTurn());
        assertEquals(4, Movement.zoneAt(s, 5));
        assertEquals(3, Movement.zoneAt(s, 6));
        assertEquals(2, Movement.zoneAt(s, 7));
        assertFalse(MissionLifecycle.canCancelMission(s));

        MissionLifecycle.advance(s, 8);
        assertEquals(1, s.getZoneIndex());
        assertEquals(StackStatus.IN_POSITION, s.getStatus());
    }

    @Test
    void cancellingToAFartherZoneTakesLonger() {
        BattleStack s = stack(2, 10);
        launch(s, recon, 5);
        MissionLifecycle.advance(s, 8);                            // en destino (zona 4)
        Retreat.cancelMission(s, 0, 9, geometry);         // de la 4 a la 0: 550 / (150 × 1,5) = 3 turnos

        assertEquals(StackStatus.IN_TRANSIT, s.getStatus());     // la retirada no dispara y tiene las ventajas del tránsito
        assertEquals(12, s.getArrivesAtTurn());
        MissionLifecycle.advance(s, 12);
        assertEquals(0, s.getZoneIndex());
    }

    @Test
    void anOrderWithADestinationChoiceGoesToTheChosenZone() {
        OrderType scouting = order("RECON", 1, 2, 2, true);
        scouting.setMaxZoneOffset(2);
        BattleStack s = stack(3, 10);

        assertEquals(List.of(4, 5), MissionLifecycle.missionDestinations(s, scouting));
        assertEquals(5, MissionLifecycle.missionDestination(s, scouting, 5));
        assertEquals(4, MissionLifecycle.missionDestination(s, scouting, null));   // sin elegir: 1 zona
        assertEquals(4, MissionLifecycle.missionDestination(s, scouting, 7));      // fuera de rango: la de por defecto
        // cerca del final del campo solo quedan las zonas que existen
        assertEquals(List.of(8), MissionLifecycle.missionDestinations(stack(7, 10), scouting));
        // una orden sin elección va siempre a su desplazamiento
        assertEquals(List.of(5), MissionLifecycle.missionDestinations(s, recon));
        assertEquals(5, MissionLifecycle.missionDestination(s, recon, 4));
    }

    // ---------- Ayudas ----------

    @Test
    void onlyTheEmergencyWithdrawalCounts() {
        BattleStack s = stack(4, 10);
        s.setMissionPhase(MissionPhase.RETURNING);
        s.setStatus(StackStatus.IN_TRANSIT);
        assertTrue(Retreat.inEmergencyWithdrawal(s), "retirada: vuelve en tránsito y sin orden");

        s.setStatus(StackStatus.ON_MISSION);
        assertFalse(Retreat.inEmergencyWithdrawal(s), "el repliegue controlado sigue combatiendo");

        s.setStatus(StackStatus.IN_TRANSIT);
        s.setMissionOrder(recon);
        assertFalse(Retreat.inEmergencyWithdrawal(s), "la vuelta normal de una misión");
    }

    private void launch(BattleStack s, OrderType type, int currentTurn) {
        SideRole role = s.getSide().getSideRole();
        int destination = BattleRules.destinationZone(role, s.getZoneIndex(), type.getZoneOffset());
        int travel = type.getZoneOffset() == 0
                ? 0
                : geometry.travelTurns(s.getZoneIndex(), destination, s.getShipClass().getSpeed());
        MissionLifecycle.startMission(s, type, destination, travel, currentTurn);
    }

    @Test
    void theSpeedModifierShortensTripsAndPassesToTheSplitPart() {
        BattleStack s = stack(4, 10);                            // caza a 150 (a crucero, el 75 %: 112)
        s.setSpeedFactor(1.2);
        assertEquals(135, Throttle.speed(s));
        assertEquals(270, Retreat.withdrawSpeed(s));     // la retirada, con los postquemadores (225 × 1,2)
        BattleStack part = SplitMerge.split(s, 5);
        assertEquals(1.2, part.getSpeedFactor(), 1e-9);
    }

    @Test
    void aMissionGoesToItsZoneOrTheNextAndComesBack() {
        OrderType supportFire = order("PATROL", 0, 1, 2, true);
        supportFire.setMaxZoneOffset(1);
        supportFire.setMovementMode(MovementMode.ADVANCE);
        BattleStack s = stack(3, 10);
        assertEquals(List.of(3, 4), MissionLifecycle.missionDestinations(s, supportFire));

        // En su zona: en destino ya este turno (5) y libre al terminarlo.
        MissionLifecycle.startMission(s, supportFire, 3, 0, 5);
        assertEquals(MissionPhase.ON_STATION, s.getMissionPhase());
        assertEquals(5, MissionLifecycle.missionLastTurn(supportFire, 0, 5));
        MissionLifecycle.advance(s, 6);
        assertEquals(StackStatus.IN_POSITION, s.getStatus());
        assertEquals(3, s.getZoneIndex());

        // A la siguiente: viaja 1 turno, está en destino el 6 y vuelve a su origen.
        BattleStack t = stack(3, 10);
        MissionLifecycle.startMission(t, supportFire, 4, 1, 5);
        MissionLifecycle.advance(t, 6);
        assertEquals(MissionPhase.ON_STATION, t.getMissionPhase());
        assertEquals(4, t.getZoneIndex());
        assertEquals(7, MissionLifecycle.missionLastTurn(supportFire, 1, 5));   // la misión, con la vuelta
        assertEquals(6, MissionLifecycle.stationLastTurn(supportFire, 1, 5));   // sus bonificaciones, solo en destino
        MissionLifecycle.advance(t, 7);
        assertEquals(MissionPhase.RETURNING, t.getMissionPhase());
        assertEquals(StackStatus.ON_MISSION, t.getStatus(), "vuelve combatiendo, como en la ida");
        MissionLifecycle.advance(t, 8);
        assertEquals(StackStatus.IN_POSITION, t.getStatus());
        assertEquals(3, t.getZoneIndex());
    }

    @Test
    void aFightingMissionReturnsFastAndStillFighting() {
        OrderType air = order("PATROL", 0, 1, 2, true);
        air.setMaxZoneOffset(2);
        air.setMovementMode(MovementMode.ADVANCE);
        BattleStack s = stack(3, 10);   // caza a 150: de la zona 3 a la 5 (400 unidades), 3 turnos de ida
        MissionLifecycle.startMission(s, air, 5, 3, 5);
        assertEquals(StackStatus.ON_MISSION, s.getStatus(), "va combatiendo");
        MissionLifecycle.advance(s, 8, geometry);
        assertEquals(MissionPhase.ON_STATION, s.getMissionPhase());
        MissionLifecycle.advance(s, 9, geometry);
        assertEquals(MissionPhase.RETURNING, s.getMissionPhase());
        assertEquals(StackStatus.ON_MISSION, s.getStatus(), "vuelve combatiendo");
        assertEquals(11, s.getArrivesAtTurn(), "vuelve a 225 (×1,5): 2 turnos en vez de 3");
        MissionLifecycle.advance(s, 11, geometry);
        assertEquals(StackStatus.IN_POSITION, s.getStatus());
        assertEquals(3, s.getZoneIndex());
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
        c.setAfterburnerSpeed(225);   // postquemadores: ×1,5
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
