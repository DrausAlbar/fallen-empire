package com.microgames.fallenempire.battle.combat;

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
import com.microgames.fallenempire.battle.mechanics.ammo.Ammo;
import com.microgames.fallenempire.battle.mechanics.signature.EmissionFormulas;

/** Postquemadores al volver de una misión cumplida y vuelta sigilosa del reconocimiento. */
class AfterburnerAndSilentReturnTest {

    @Test
    void afterburnersOnlyBurnWhenReturningFromACompletedMission() {
        BattleStack s = stack(attack());
        s.setMissionPhase(MissionPhase.ON_STATION);
        assertFalse(Afterburners.afterburnersOn(s));
        s.setMissionPhase(MissionPhase.RETURNING);
        assertTrue(Afterburners.afterburnersOn(s));
        assertEquals(225, Afterburners.afterburnerSpeed(s));
        s.setMissionOrder(null);   // retirada de emergencia (sin orden, en tránsito): también con postquemadores
        s.setStatus(com.microgames.fallenempire.battle.entities.StackStatus.IN_TRANSIT);
        assertTrue(Afterburners.afterburnersOn(s));
    }

    @Test
    void theThrottleScalesSpeedAndIsIgnoredWithAfterburners() {
        BattleStack s = stack(attack());
        assertEquals(112, Throttle.speed(s), "a crucero (75 %), el 75 % de la velocidad de la clase");
        assertEquals(1.0, EmissionFormulas.throttleFactor(Throttle.throttle(s), Throttle.CRUISE_THROTTLE), 1e-9, "a crucero la térmica no cambia");
        assertEquals(112.5, Throttle.currentSpeed(s), 1e-9, "para esquivar cuenta la velocidad a la que va");
        s.setThrottle(100);
        assertEquals(1.0, Throttle.throttleFactor(s), 1e-9);
        assertEquals(150, Throttle.speed(s), "al 100 %, la velocidad de la clase");
        s.setThrottle(50);
        assertEquals(0.5, Throttle.throttleFactor(s), 1e-9);
        assertEquals(50 / 75.0, EmissionFormulas.throttleFactor(Throttle.throttle(s), Throttle.CRUISE_THROTTLE), 1e-9);
        s.setMissionPhase(MissionPhase.RETURNING);
        assertEquals(1.0, Throttle.throttleFactor(s), 1e-9, "con postquemadores la marcha no cuenta");
        assertEquals(225, Throttle.currentSpeed(s), 1e-9, "esquiva a la velocidad de los postquemadores");
    }

    @Test
    void aMissionWithItsOwnThrottleUsesItOutboundAndOnStation() {
        OrderType support = attack();
        support.setThrottle(100);
        BattleStack s = stack(support);
        assertEquals(150, Throttle.missionSpeed(s, support), "al 100 %: la velocidad de la clase");
        s.setMissionPhase(MissionPhase.OUTBOUND);
        assertEquals(100, Throttle.throttle(s));
        s.setMissionPhase(MissionPhase.ON_STATION);
        assertEquals(100, Throttle.throttle(s));
        s.setMissionPhase(MissionPhase.RETURNING);
        assertEquals(75, Throttle.throttle(s), "a la vuelta, los postquemadores");
        assertEquals(2, Ammo.shotsPerTurn(0.5), "cadencia ×0,5: dos disparos por turno");
    }

    @Test
    void theReconReturnsStealthilyUntilItIsDetected() {
        BattleStack recon = stack(recon());
        recon.setMissionPhase(MissionPhase.RETURNING);
        recon.setOriginZone(2);
        recon.setZoneIndex(4);
        recon.setArrivesAtTurn(20);
        assertFalse(Afterburners.afterburnersOn(recon), "vuelve sigiloso, sin postquemadores");
        Afterburners.igniteAfterburners(recon, 10, null);
        assertEquals(10, recon.getAfterburnerFromTurn());
        assertTrue(Afterburners.afterburnersOn(recon), "detectado en la vuelta: los enciende");
        Afterburners.igniteAfterburners(recon, 12, null);
        assertEquals(10, recon.getAfterburnerFromTurn(), "solo la primera vez");
    }

    @Test
    void theAdvanceTravelsAtTheChosenSpeed() {
        OrderType advance = attack();
        advance.setCode("ADVANCE");
        assertEquals(null, Throttle.chosenThrottle(advance, 100), "sin speedChoice no se elige");
        advance.setSpeedChoice(true);
        assertEquals(100, Throttle.chosenThrottle(advance, 100));
        assertEquals(null, Throttle.chosenThrottle(advance, 90), "solo 50, 75, 100 o postquemadores");
        BattleStack s = stack(advance);
        assertEquals(75, Throttle.missionSpeed(s, advance, 50));
        assertEquals(150, Throttle.missionSpeed(s, advance, 100));
        assertEquals(225, Throttle.missionSpeed(s, advance, Throttle.AFTERBURNER_CHOICE));
        s.setMissionPhase(MissionPhase.OUTBOUND);
        s.setMissionThrottle(50);
        assertEquals(50, Throttle.throttle(s));
        assertFalse(Afterburners.afterburnersOn(s));
        s.setMissionThrottle(Throttle.AFTERBURNER_CHOICE);
        assertTrue(Afterburners.afterburnersOn(s), "con los postquemadores elegidos, encendidos en la ida");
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
