package com.microgames.fallenempire.battle.maneuvers;

import com.microgames.fallenempire.battle.rules.ZoneGeometry;
import com.microgames.fallenempire.battle.missions.common.MissionOutcome;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;
import com.microgames.fallenempire.battle.missions.common.Retreat;
import com.microgames.fallenempire.battle.mechanics.propulsion.Afterburners;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import com.microgames.fallenempire.battle.missions.common.MissionControls;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.combat.EmergencyManeuvers;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.SensorMode;
import com.microgames.fallenempire.battle.entities.SensorPower;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;

/** Misión de reconocimiento: alcance, controles fijados, estados y la misión cancelada (Reconnaissance). */
class ReconnaissanceTest {

    private final OrderType recon = recon();

    // ---------- Alcance ----------

    @Test
    void withoutContactsAheadItReachesTheEndOfTheField() {
        BattleStack s = stack(SideRole.ATTACKER, 2);
        assertEquals(List.of(2, 3, 4, 5, 6, 7, 8), Reconnaissance.destinations(s, Set.of()));
        assertEquals(List.of(2, 3, 4, 5, 6, 7, 8), Reconnaissance.destinations(s, Set.of(1)), "un contacto detrás no limita");
    }

    @Test
    void itReachesUpToTheZoneOfTheFirstContact() {
        BattleStack s = stack(SideRole.ATTACKER, 2);
        assertEquals(List.of(2, 3, 4, 5), Reconnaissance.destinations(s, Set.of(7, 5)));
        assertEquals(List.of(2), Reconnaissance.destinations(s, Set.of(2)), "con un contacto en su zona, solo la suya");
    }

    @Test
    void theDefenderLooksTowardsTheLowerZones() {
        BattleStack s = stack(SideRole.DEFENDER, 6);
        assertEquals(List.of(6, 5, 4, 3), Reconnaissance.destinations(s, Set.of(3, 8)));
    }

    // ---------- Requisitos ----------

    @Test
    void itLeavesOnlyHiddenAndWithHalfItsFuel() {
        assertTrue(Reconnaissance.hidden(19.9));
        assertFalse(Reconnaissance.hidden(20), "en Contacto ya lo ven");
        BattleStack s = stack(SideRole.ATTACKER, 2);
        s.setFuel(50);
        assertTrue(Reconnaissance.enoughFuel(s));
        s.setFuel(49);
        assertFalse(Reconnaissance.enoughFuel(s));
    }

    // ---------- Controles ----------

    @Test
    void theMissionSetsTheSensorsWhateverThePlayerChose() {
        BattleStack s = stack(SideRole.ATTACKER, 2);
        s.setSensorMode(SensorMode.ACTIVE);
        s.setSensorPower(SensorPower.HIGH);
        assertEquals(SensorMode.ACTIVE, MissionControls.sensorMode(s), "sin misión, los del jugador");

        start(s, MissionPhase.OUTBOUND);
        assertEquals(SensorMode.PASSIVE, MissionControls.sensorMode(s));
        assertEquals(SensorPower.LOW, MissionControls.sensorPower(s));

        s.setMissionPhase(MissionPhase.ON_STATION);
        assertEquals(SensorMode.PASSIVE, MissionControls.sensorMode(s), "en destino, por defecto, solo escucha");
        assertEquals(s.getSensorSweep(), Reconnaissance.sensorSweep(s));

        s.setReconSensorMode(SensorMode.ACTIVE);   // lo eligió al dar la orden
        assertEquals(SensorMode.ACTIVE, MissionControls.sensorMode(s), "reconocimiento activo: radar encendido");
        assertEquals(SensorPower.LOW, MissionControls.sensorPower(s), "a potencia baja");
        assertEquals(Reconnaissance.ACTIVE_STATION_SWEEP, Reconnaissance.sensorSweep(s), "y enfocado");

        s.setMissionPhase(MissionPhase.OUTBOUND);
        assertEquals(SensorMode.PASSIVE, MissionControls.sensorMode(s), "en el viaje, siempre pasivo");
    }

    @Test
    void theMissionKeepsAfterburnersAndEmergencyManeuversOffAndSetsTheThrottle() {
        BattleStack s = stack(SideRole.ATTACKER, 2);
        s.setAfterburners(true);
        s.setEmergencyManeuvers(true);
        start(s, MissionPhase.ON_STATION);
        assertFalse(Afterburners.afterburnersWanted(s));
        assertFalse(Afterburners.emergencyManeuversWanted(s));
        assertEquals(Reconnaissance.MISSION_THROTTLE, Throttle.throttle(s));

        s.setMissionPhase(MissionPhase.RETURNING);   // misión cumplida: empieza la vuelta a la marcha de la misión
        Reconnaissance.startReturn(s);
        assertEquals(Reconnaissance.MISSION_THROTTLE, Throttle.throttle(s));
        assertFalse(MissionControls.controlsLocked(s), "los controles quedan libres");
        s.setThrottle(100);
        assertEquals(100, Throttle.throttle(s), "y el jugador cambia la marcha");
        Afterburners.igniteAfterburners(s, 7, null);   // le dispararon volviendo: enciende postquemadores y maniobras
        assertTrue(Afterburners.afterburnersWanted(s));
        assertTrue(EmergencyManeuvers.active(s));
    }

    // ---------- Estados ----------

    @Test
    void attackedInMissionOrCancelledItFails() {
        BattleStack s = stack(SideRole.ATTACKER, 2);
        start(s, MissionPhase.OUTBOUND);
        assertEquals(Reconnaissance.Outcome.FAIL, Reconnaissance.outcome(s, 0, true));
        s.setMissionPhase(MissionPhase.CANCELLED);
        assertEquals(Reconnaissance.Outcome.FAIL, Reconnaissance.outcome(s, 0, true));
    }

    @Test
    void detectedToAnalyzingInMissionItIsCancelled() {
        BattleStack s = stack(SideRole.ATTACKER, 2);
        start(s, MissionPhase.ON_STATION);
        assertEquals(Reconnaissance.Outcome.NONE, Reconnaissance.outcome(s, 59, false));
        assertEquals(Reconnaissance.Outcome.CANCEL, Reconnaissance.outcome(s, 60, false));
        assertEquals(Reconnaissance.Outcome.FAIL, Reconnaissance.outcome(s, 60, true), "si además le disparan, fracasa");
    }

    @Test
    void attackedOnItsWayBackAfterSucceedingItOnlyBurnsAfterburners() {
        BattleStack s = stack(SideRole.ATTACKER, 2);
        start(s, MissionPhase.RETURNING);
        assertEquals(Reconnaissance.Outcome.NONE, Reconnaissance.outcome(s, 90, false), "verlo de vuelta no hace nada");
        assertEquals(Reconnaissance.Outcome.AFTERBURNERS, Reconnaissance.outcome(s, 90, true));
        s.setAfterburnerFromTurn(3);
        assertEquals(Reconnaissance.Outcome.NONE, Reconnaissance.outcome(s, 90, true), "solo la primera vez");
    }

    @Test
    void aCancelledMissionGoesBackToItsOriginAndEndsWithTheCooldownOfItsOrder() {
        BattleStack s = stack(SideRole.ATTACKER, 2);
        MissionLifecycle.startMission(s, recon, 4, 3, 1);
        MissionLifecycle.advance(s, 4);                       // llega a la zona 4
        assertEquals(MissionPhase.ON_STATION, s.getMissionPhase());

        MissionLifecycle.cancelToOrigin(s, 5, ZoneGeometry.STANDARD);
        assertEquals(MissionPhase.CANCELLED, s.getMissionPhase());
        assertEquals(StackStatus.IN_TRANSIT, s.getStatus());
        assertEquals(MissionLifecycle.CANCELLED_THROTTLE, Throttle.throttle(s));
        assertTrue(MissionControls.controlsLocked(s));
        assertEquals(1, Retreat.defaultRetreatZone(s), "si fracasa, se retira a la zona anterior a su origen");

        MissionOutcome end = MissionLifecycle.advance(s, s.getArrivesAtTurn());
        assertEquals(MissionOutcome.Kind.FINISHED, end.kind());
        assertEquals(recon, end.finishedOrder(), "el enfriamiento de la orden empieza al llegar");
        assertEquals(2, s.getZoneIndex());
        assertEquals(MissionPhase.NONE, s.getMissionPhase());
    }

    @Test
    void theWithdrawalUsesAfterburnersAndEmergencyManeuvers() {
        BattleStack s = stack(SideRole.ATTACKER, 4);
        s.setMissionPhase(MissionPhase.RETURNING);
        s.setStatus(StackStatus.IN_TRANSIT);   // retirada: vuelve en tránsito y sin orden
        assertTrue(Afterburners.afterburnersWanted(s));
        assertTrue(Afterburners.emergencyManeuversWanted(s));
        assertTrue(EmergencyManeuvers.active(s));
    }

    // ---------- Ayudas ----------

    private void start(BattleStack s, MissionPhase phase) {
        s.setMissionOrder(recon);
        s.setMissionPhase(phase);
        s.setOriginZone(s.getZoneIndex());
        s.setStatus(phase == MissionPhase.ON_STATION ? StackStatus.ON_MISSION : StackStatus.IN_TRANSIT);
    }

    private static OrderType recon() {
        OrderType t = new OrderType();
        ReflectionTestUtils.setField(t, "id", 30L);
        t.setCode(Reconnaissance.ORDER_CODE);
        t.setBehavior(OrderBehavior.RECONNAISSANCE);
        t.setDurationTurns(Reconnaissance.STATION_TICKS);
        t.setCooldownTurns(Reconnaissance.COOLDOWN_TICKS);
        t.setThrottle(Reconnaissance.MISSION_THROTTLE);
        t.setAutoReturn(true);
        return t;
    }

    private static BattleStack stack(SideRole role, int zone) {
        BattleSide side = new BattleSide();
        ReflectionTestUtils.setField(side, "id", role == SideRole.ATTACKER ? 1L : 2L);
        side.setSideRole(role);
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", 1L);
        c.setCode("LIGHT_FIGHTER");
        c.setSpeed(100);
        c.setAfterburnerSpeed(150);
        c.setEmergencyManeuvers(true);
        BattleStack s = new BattleStack();
        ReflectionTestUtils.setField(s, "id", 10L);
        s.setSide(side);
        s.setShipClass(c);
        s.setZoneIndex(zone);
        s.setShipCount(6);
        s.setStatus(StackStatus.IN_POSITION);
        return s;
    }
}
