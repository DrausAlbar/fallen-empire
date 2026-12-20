package com.microgames.fallenempire.battle.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;
import com.microgames.fallenempire.battle.maneuvers.ZoneGeometry;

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
        StackManeuvers.burnFuel(s, 5, null);
        assertEquals(100, s.getFuel(), 1e-9, "sin postquemadores no gasta");
        s.setMissionPhase(MissionPhase.RETURNING);
        StackManeuvers.burnFuel(s, 5, null);
        assertEquals(100 - Fuel.BURN_PER_TICK, s.getFuel(), 1e-9);
    }

    @Test
    void withoutFuelTheAfterburnersDoNotIgnite() {
        BattleStack s = stack();
        s.setMissionPhase(MissionPhase.RETURNING);
        s.setFuel(0);
        assertFalse(StackManeuvers.afterburnersOn(s));
        assertTrue(StackManeuvers.afterburnersWanted(s));
        assertEquals(150, StackManeuvers.afterburnerSpeed(s), "a su velocidad normal");
        assertEquals(150, StackManeuvers.withdrawSpeed(s));
    }

    @Test
    void theChosenAfterburnersWithoutFuelGoAtFullThrottle() {
        BattleStack s = stack();
        s.setFuel(0);
        s.setMissionPhase(MissionPhase.OUTBOUND);
        s.setMissionThrottle(StackManeuvers.AFTERBURNER_CHOICE);
        assertEquals(100, StackManeuvers.throttle(s));
        assertEquals(150, StackManeuvers.speed(s));
    }

    @Test
    void runningOutMidTripSlowsTheRestOfTheTrip() {
        ZoneGeometry g = ZoneGeometry.STANDARD;
        BattleStack s = stack();
        s.setMissionPhase(MissionPhase.RETURNING);
        s.setZoneIndex(6);
        s.setPosition(g.center(6));
        s.setOriginZone(1);
        int travel = g.travelTurnsFrom(g.center(6), 1, StackManeuvers.afterburnerSpeed(s));
        s.setMissionTravelTurns(travel);
        s.setArrivesAtTurn(10 + travel);
        s.setFuel(Fuel.BURN_PER_TICK);   // le queda un tick

        int before = StackManeuvers.positionAt(s, 11, g);
        StackManeuvers.burnFuel(s, 11, g);

        assertEquals(0, s.getFuel(), 1e-9);
        assertFalse(StackManeuvers.afterburnersOn(s));
        assertEquals(before, StackManeuvers.positionAt(s, 11, g), "sigue desde donde estaba");
        int left = g.travelTurnsFrom(before, 1, StackManeuvers.speed(s));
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
        StackManeuvers.burnFuel(s, 5, null);
        assertEquals(99, s.getFuel(), 1e-9);
        s.setMissionPhase(MissionPhase.RETURNING);   // con los postquemadores encendidos: 2 + 1
        StackManeuvers.burnFuel(s, 6, null);
        assertEquals(96, s.getFuel(), 1e-9);
    }

    @Test
    void emergencyManeuversSwitchOffWhenTheFuelRunsOut() {
        BattleStack s = stack();
        s.getShipClass().setEmergencyManeuvers(true);
        s.setEmergencyManeuvers(true);
        s.setFuel(0.5);
        StackManeuvers.burnFuel(s, 5, null);
        assertEquals(0, s.getFuel(), 1e-9);
        assertFalse(s.isEmergencyManeuvers(), "se apagan solas");
    }

    @Test
    void groupsStartWithPassiveSensorsAtHalfPower() {
        BattleStack s = new BattleStack();
        assertEquals(com.microgames.fallenempire.battle.entities.SensorMode.PASSIVE, s.getSensorMode());
        assertEquals(0.5, com.microgames.fallenempire.battle.entities.SensorMode.PASSIVE.quality(), 1e-9);
    }

    private static BattleStack stack() {
        ShipClass c = new ShipClass();
        c.setSpeed(150);
        c.setAfterburnerSpeed(225);
        OrderType o = new OrderType();
        o.setCode("SUPPORT_FIRE");
        o.setAutoReturn(true);
        BattleStack s = new BattleStack();
        s.setShipClass(c);
        s.setShipCount(10);
        s.setMissionOrder(o);
        return s;
    }
}
