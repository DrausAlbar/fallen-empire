package com.microgames.fallenempire.battle.combat;

import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import com.microgames.fallenempire.battle.missions.common.Retreat;
import com.microgames.fallenempire.battle.mechanics.propulsion.Afterburners;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.rules.ZoneGeometry;

/** Combustible de los postquemadores: coste del depósito, gasto por tick y qué pasa al acabarse. */
class FuelTest {

    @Test
    void theTankCostsTheTotalThrustOverOneHundred() {
        assertEquals(3, Fuel.tankCost(300), 1e-9, "caza ligero: 1 propulsor ligero");
        assertEquals(20, Fuel.tankCost(2000), 1e-9, "acorazado: 1 propulsor pesado");
        assertEquals(14.4, Fuel.tankCost(2 * 720), 1e-9, "destructor: 2 propulsores medios");
    }

    @Test
    void itBurnsOnlyWithTheAfterburnersOn() {
        BattleStack s = stack();
        s.setMissionPhase(MissionPhase.ON_STATION);
        Afterburners.burnFuel(s, 5, null);
        assertEquals(100, s.getFuel(), 1e-9, "sin postquemadores no gasta");
        s.setMissionPhase(MissionPhase.RETURNING);
        Afterburners.burnFuel(s, 5, null);
        assertEquals(100 - Fuel.BURN_PER_TICK, s.getFuel(), 1e-9);
    }

    @Test
    void withoutFuelTheAfterburnersDoNotIgnite() {
        BattleStack s = stack();
        s.setMissionPhase(MissionPhase.RETURNING);
        s.setFuel(0);
        assertFalse(Afterburners.afterburnersOn(s));
        assertTrue(Afterburners.afterburnersWanted(s));
        assertEquals(150, Afterburners.afterburnerSpeed(s), "a su velocidad normal");
        assertEquals(150, Retreat.withdrawSpeed(s));
    }

    @Test
    void theChosenAfterburnersWithoutFuelGoAtFullThrottle() {
        BattleStack s = stack();
        s.setFuel(0);
        s.setMissionPhase(MissionPhase.OUTBOUND);
        s.setMissionThrottle(Throttle.AFTERBURNER_CHOICE);
        assertEquals(100, Throttle.throttle(s));
        assertEquals(150, Throttle.speed(s));
    }

    @Test
    void runningOutMidTripSlowsTheRestOfTheTrip() {
        ZoneGeometry g = ZoneGeometry.STANDARD;
        BattleStack s = stack();
        s.setMissionPhase(MissionPhase.RETURNING);
        s.setZoneIndex(6);
        s.setPosition(g.center(6));
        s.setOriginZone(1);
        int travel = g.travelTurnsFrom(g.center(6), 1, Afterburners.afterburnerSpeed(s));
        s.setMissionTravelTurns(travel);
        s.setArrivesAtTurn(10 + travel);
        s.setFuel(Fuel.BURN_PER_TICK);   // le queda un tick

        int before = Movement.positionAt(s, 11, g);
        Afterburners.burnFuel(s, 11, g);

        assertEquals(0, s.getFuel(), 1e-9);
        assertFalse(Afterburners.afterburnersOn(s));
        assertEquals(before, Movement.positionAt(s, 11, g), "sigue desde donde estaba");
        int left = g.travelTurnsFrom(before, 1, Throttle.speed(s));
        assertEquals(12 + left, s.getArrivesAtTurn(), "el resto, a la velocidad normal");
        assertTrue(s.getArrivesAtTurn() > 10 + travel, "llega más tarde");
    }

    @Test
    void emergencyManeuversNeedThePropulsionAndFuelAndRaiseManeuverability() {
        BattleStack s = stack();
        s.getShipClass().setManeuverability(2.0);
        s.setEmergencyManeuvers(true);
        assertFalse(EmergencyManeuvers.active(s), "su propulsión no las permite");
        assertEquals(2.0, EmergencyManeuvers.maneuverability(s), 1e-9);
        s.getShipClass().setEmergencyManeuvers(true);
        assertTrue(EmergencyManeuvers.active(s));
        assertEquals(2.5, EmergencyManeuvers.maneuverability(s), 1e-9, "+25 %");
        s.setFuel(0);
        assertFalse(EmergencyManeuvers.active(s), "sin combustible no funcionan");
    }

    @Test
    void emergencyManeuversBurnOnePercentAndAddToTheAfterburners() {
        BattleStack s = stack();
        s.getShipClass().setEmergencyManeuvers(true);
        s.setEmergencyManeuvers(true);
        Afterburners.burnFuel(s, 5, null);
        assertEquals(99, s.getFuel(), 1e-9);
        s.setMissionPhase(MissionPhase.RETURNING);   // con los postquemadores encendidos: 2 + 1
        Afterburners.burnFuel(s, 6, null);
        assertEquals(96, s.getFuel(), 1e-9);
    }

    @Test
    void emergencyManeuversSwitchOffWhenTheFuelRunsOut() {
        BattleStack s = stack();
        s.getShipClass().setEmergencyManeuvers(true);
        s.setEmergencyManeuvers(true);
        s.setFuel(0.5);
        Afterburners.burnFuel(s, 5, null);
        assertEquals(0, s.getFuel(), 1e-9);
        assertFalse(s.isEmergencyManeuvers(), "se apagan solas");
    }

    @Test
    void groupsStartWithPassiveSensorsAndTheRadarOff() {
        BattleStack s = new BattleStack();
        assertEquals(com.microgames.fallenempire.battle.entities.SensorMode.PASSIVE, s.getSensorMode());
        assertEquals(0.0, com.microgames.fallenempire.battle.entities.SensorMode.PASSIVE.quality(), 1e-9);
        assertFalse(com.microgames.fallenempire.battle.entities.SensorMode.PASSIVE.radarOn());
    }

    @Test
    void theShownSpeedIsTheAfterburnerSpeedWhileTheyBurn() {
        BattleStack s = stack();
        s.setThrottle(75);
        assertEquals(112, Throttle.travelSpeed(s), "sin misión: su marcha (150 × 0,75)");
        s.setMissionPhase(MissionPhase.OUTBOUND);
        s.setMissionThrottle(Throttle.AFTERBURNER_CHOICE);
        assertTrue(Afterburners.afterburnersOn(s));
        assertEquals(225, Throttle.travelSpeed(s), "con los postquemadores, su velocidad");
        s.setFuel(0);
        assertEquals(150, Throttle.travelSpeed(s), "sin combustible, a toda marcha");
    }

    @Test
    void manualAfterburnersInPositionGoFasterBurnAndSwitchOffWhenEmpty() {
        BattleStack s = stack();
        s.setMissionOrder(null);
        s.setMissionPhase(MissionPhase.NONE);
        s.setThrottle(75);
        Afterburners.setAfterburners(s, true, 10, ZoneGeometry.STANDARD);
        assertTrue(Afterburners.afterburnersOn(s));
        assertEquals(225, Throttle.travelSpeed(s), "en posición, a la velocidad de los postquemadores");
        assertEquals(225, Throttle.currentSpeed(s), 1e-9, "la que usa la evasión");

        s.setFuel(Fuel.BURN_PER_TICK);
        Afterburners.burnFuel(s, 11, ZoneGeometry.STANDARD);
        assertFalse(s.isAfterburners(), "se apagan solos sin combustible");
        assertEquals(112, Throttle.travelSpeed(s), "vuelve a su marcha");
    }

    @Test
    void manualAfterburnersMidTripRetimeTheRestOfTheTrip() {
        ZoneGeometry g = ZoneGeometry.STANDARD;
        BattleStack s = stack();
        s.setMissionPhase(MissionPhase.OUTBOUND);
        s.setThrottle(50);
        s.setZoneIndex(1);
        s.setPosition(g.center(1));
        s.setDestinationZone(7);
        int travel = g.travelTurnsFrom(g.center(1), 7, Throttle.speed(s));
        s.setMissionTravelTurns(travel);
        s.setArrivesAtTurn(10 + travel);

        Afterburners.setAfterburners(s, true, 12, g);
        int on = s.getArrivesAtTurn();
        assertTrue(on < 10 + travel, "con los postquemadores llega antes");

        Afterburners.setAfterburners(s, false, 13, g);
        assertTrue(s.getArrivesAtTurn() > on, "al apagarlos, más tarde");
    }

    @Test
    void aMissionStartedWithManualAfterburnersTravelsWithThem() {
        BattleStack s = stack();
        s.setAfterburners(true);
        assertEquals(225, Throttle.missionSpeed(s, null, 50));
        assertEquals(225, Throttle.missionSpeed(s, null));
        s.setFuel(0);
        assertEquals(75, Throttle.missionSpeed(s, null, 50), "sin combustible, la marcha elegida");
    }

    private static BattleStack stack() {
        ShipClass c = new ShipClass();
        c.setSpeed(150);
        c.setAfterburnerSpeed(225);
        OrderType o = new OrderType();
        o.setCode("PATROL");
        o.setAutoReturn(true);
        BattleStack s = new BattleStack();
        s.setShipClass(c);
        s.setShipCount(10);
        s.setMissionOrder(o);
        return s;
    }
}
