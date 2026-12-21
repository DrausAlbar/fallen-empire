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

/** Postquemadores al volver de una misión cumplida y vuelta sigilosa del reconocimiento. */
class AfterburnerAndSilentReturnTest {

    @Test
    void afterburnersOnlyBurnWhenReturningFromACompletedMission() {
        BattleStack s = stack(attack());
        s.setMissionPhase(MissionPhase.ON_STATION);
        assertFalse(StackManeuvers.afterburnersOn(s));
        s.setMissionPhase(MissionPhase.RETURNING);
        assertTrue(StackManeuvers.afterburnersOn(s));
        assertEquals(225, StackManeuvers.afterburnerSpeed(s));
        s.setMissionOrder(null);   // retirada de emergencia (sin orden, en tránsito): también con postquemadores
        s.setStatus(com.microgames.fallenempire.battle.entities.StackStatus.IN_TRANSIT);
        assertTrue(StackManeuvers.afterburnersOn(s));
    }

    @Test
    void theThrottleScalesSpeedAndIsIgnoredWithAfterburners() {
        BattleStack s = stack(attack());
        assertEquals(112, StackManeuvers.speed(s), "a crucero (75 %), el 75 % de la velocidad de la clase");
        assertEquals(1.0, EmissionFormulas.throttleFactor(StackManeuvers.throttle(s), StackManeuvers.CRUISE_THROTTLE), 1e-9, "a crucero la térmica no cambia");
        assertEquals(112.5, StackManeuvers.currentSpeed(s), 1e-9, "para esquivar cuenta la velocidad a la que va");
        s.setThrottle(100);
        assertEquals(1.0, StackManeuvers.throttleFactor(s), 1e-9);
        assertEquals(150, StackManeuvers.speed(s), "al 100 %, la velocidad de la clase");
        s.setThrottle(50);
        assertEquals(0.5, StackManeuvers.throttleFactor(s), 1e-9);
        assertEquals(50 / 75.0, EmissionFormulas.throttleFactor(StackManeuvers.throttle(s), StackManeuvers.CRUISE_THROTTLE), 1e-9);
        s.setMissionPhase(MissionPhase.RETURNING);
        assertEquals(1.0, StackManeuvers.throttleFactor(s), 1e-9, "con postquemadores la marcha no cuenta");
        assertEquals(225, StackManeuvers.currentSpeed(s), 1e-9, "esquiva a la velocidad de los postquemadores");
    }

    @Test
    void aMissionWithItsOwnThrottleUsesItOutboundAndOnStation() {
        OrderType support = attack();
        support.setThrottle(100);
        BattleStack s = stack(support);
        assertEquals(150, StackManeuvers.missionSpeed(s, support), "al 100 %: la velocidad de la clase");
        s.setMissionPhase(MissionPhase.OUTBOUND);
        assertEquals(100, StackManeuvers.throttle(s));
        s.setMissionPhase(MissionPhase.ON_STATION);
        assertEquals(100, StackManeuvers.throttle(s));
        s.setMissionPhase(MissionPhase.RETURNING);
        assertEquals(75, StackManeuvers.throttle(s), "a la vuelta, los postquemadores");
        assertEquals(2, Ammo.shotsPerTurn(0.5), "cadencia ×0,5: dos disparos por turno");
    }

    @Test
    void theReconReturnsStealthilyUntilItIsDetected() {
        BattleStack recon = stack(recon());
        recon.setMissionPhase(MissionPhase.RETURNING);
        recon.setOriginZone(2);
        recon.setZoneIndex(4);
        recon.setArrivesAtTurn(20);
        assertFalse(StackManeuvers.afterburnersOn(recon), "vuelve sigiloso, sin postquemadores");
        StackManeuvers.igniteAfterburners(recon, 10, null);
        assertEquals(10, recon.getAfterburnerFromTurn());
        assertTrue(StackManeuvers.afterburnersOn(recon), "detectado en la vuelta: los enciende");
        StackManeuvers.igniteAfterburners(recon, 12, null);
        assertEquals(10, recon.getAfterburnerFromTurn(), "solo la primera vez");
    }

    @Test
    void theAdvanceTravelsAtTheChosenSpeed() {
        OrderType advance = attack();
        advance.setCode("ADVANCE");
        assertEquals(null, StackManeuvers.chosenThrottle(advance, 100), "sin speedChoice no se elige");
        advance.setSpeedChoice(true);
        assertEquals(100, StackManeuvers.chosenThrottle(advance, 100));
        assertEquals(null, StackManeuvers.chosenThrottle(advance, 90), "solo 50, 75, 100 o postquemadores");
        BattleStack s = stack(advance);
        assertEquals(75, StackManeuvers.missionSpeed(s, advance, 50));
        assertEquals(150, StackManeuvers.missionSpeed(s, advance, 100));
        assertEquals(225, StackManeuvers.missionSpeed(s, advance, StackManeuvers.AFTERBURNER_CHOICE));
        s.setMissionPhase(MissionPhase.OUTBOUND);
        s.setMissionThrottle(50);
        assertEquals(50, StackManeuvers.throttle(s));
        assertFalse(StackManeuvers.afterburnersOn(s));
        s.setMissionThrottle(StackManeuvers.AFTERBURNER_CHOICE);
        assertTrue(StackManeuvers.afterburnersOn(s), "con los postquemadores elegidos, encendidos en la ida");
    }

    /** Misión con regreso que no es un reconocimiento: vuelve con los postquemadores. */
    private static OrderType attack() {
        OrderType o = new OrderType();
        o.setCode("PATROL");
        o.setAutoReturn(true);
        return o;
    }

    private static OrderType recon() {
        OrderType o = new OrderType();
        o.setCode("RECONNAISSANCE");
        o.setBehavior(com.microgames.fallenempire.battle.entities.OrderBehavior.RECONNAISSANCE);
        o.setAutoReturn(true);
        return o;
    }

    private static BattleStack stack(OrderType order) {
        ShipClass c = new ShipClass();
        c.setSpeed(150);
        c.setAfterburnerSpeed(225);
        BattleStack s = new BattleStack();
        s.setShipClass(c);
        s.setShipCount(10);
        s.setMissionOrder(order);
        return s;
    }
}
