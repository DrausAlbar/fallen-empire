package com.microgames.fallenempire.battle.maneuvers;

import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import com.microgames.fallenempire.battle.missions.common.MissionControls;
import com.microgames.fallenempire.battle.missions.bombing.Bombing;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.missions.common.FireControl;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.entities.Weapon;

/** Reglas de la misión de bombardeo (Bombing): destino, controles, armas, detección y vuelta. */
class BombingTest {

    private final Weapon torpedo = weapon(Bombing.STRIKE_WEAPON_CODE);
    private final Weapon cannon = weapon("CANNON");

    @Test
    void itAttacksFromTheZoneBeforeTheTarget() {
        BattleStack attacker = stack(SideRole.ATTACKER, 2);
        assertEquals(5, Bombing.destination(attacker, 6));
        assertEquals(2, Bombing.destination(attacker, 3), "el objetivo en la zona siguiente: desde la suya");
        assertEquals(2, Bombing.destination(attacker, 2), "en su zona: sin viajar");
        assertEquals(2, Bombing.destination(attacker, 0), "detrás: desde la suya");

        BattleStack defender = stack(SideRole.DEFENDER, 7);
        assertEquals(4, Bombing.destination(defender, 3), "el defensor baja el índice");
    }

    @Test
    void outboundUnseenEverythingIsLocked() {
        BattleStack s = bomber(MissionPhase.OUTBOUND);
        assertTrue(MissionControls.controlsLocked(s));
        assertTrue(MissionControls.afterburnersLocked(s));
        assertTrue(FireControl.weaponsLocked(s), "solo las bengalas");
        assertTrue(FireControl.keepsTracking(s), "sigue las pistas para atacar al llegar");
        assertEquals(Bombing.MISSION_THROTTLE, Throttle.throttle(s));
        assertEquals(Bombing.SENSOR_MODE, MissionControls.sensorMode(s));
    }

    @Test
    void detectedOutboundOnlyTheTorpedoStaysLocked() {
        BattleStack s = bomber(MissionPhase.OUTBOUND);
        assertEquals(Bombing.Outcome.NONE, Bombing.outcome(s, 19, false));
        assertEquals(Bombing.Outcome.DETECTED, Bombing.outcome(s, 20, false), "con Contacto");
        assertEquals(Bombing.Outcome.DETECTED, Bombing.outcome(s, 0, true), "o si le disparan");

        Bombing.markDetected(s, 4);
        assertEquals(Bombing.Outcome.NONE, Bombing.outcome(s, 100, true), "una sola vez");
        assertFalse(FireControl.weaponsLocked(s));
        assertTrue(FireControl.weaponLocked(s, torpedo));
        assertFalse(FireControl.weaponLocked(s, cannon));
        assertTrue(MissionControls.controlsLocked(s), "la marcha la sigue fijando la misión");
        assertFalse(MissionControls.afterburnersLocked(s), "postquemadores y maniobras, a mano");
        assertEquals(Bombing.DETECTED_THROTTLE, Throttle.throttle(s));
    }

    @Test
    void strikingAllWeaponsAreFree() {
        BattleStack s = bomber(MissionPhase.ON_STATION);
        assertFalse(FireControl.weaponsLocked(s));
        assertFalse(FireControl.weaponLocked(s, torpedo));
    }

    @Test
    void itReturnsAtFullThrottleWithFreeControls() {
        BattleStack s = bomber(MissionPhase.RETURNING);
        s.setMissionTargetId(9L);
        s.setMissionDetectedAtTurn(3);
        Bombing.startReturn(s);
        assertEquals(Bombing.RETURN_THROTTLE, s.getThrottle());
        assertTrue(s.isAfterburners());
        assertTrue(s.isEmergencyManeuvers());
        assertEquals(null, s.getMissionTargetId());
        assertFalse(MissionControls.controlsLocked(s));
        assertFalse(FireControl.weaponsLocked(s), "combate mientras vuelve");
    }

    @Test
    void cancelledItReturnsFreeAndWithoutPenalty() {
        BattleStack s = bomber(MissionPhase.CANCELLED);
        s.setThrottle(60);
        assertTrue(Bombing.cancelled(s));
        assertFalse(MissionControls.controlsLocked(s));
        assertFalse(FireControl.weaponsLocked(s));
        assertEquals(60, Throttle.throttle(s), "la marcha la elige el jugador");
        assertEquals(Reconnaissance.Outcome.NONE, Reconnaissance.outcome(s, 100, true), "si le disparan, no fracasa");
    }

    @Test
    void itNeedsAnEnemyItAnalyses() {
        BattleStack target = stack(SideRole.DEFENDER, 5);
        assertTrue(Bombing.validTarget(target, 60));
        assertFalse(Bombing.validTarget(target, 59.9));
        target.setShipCount(0);
        assertFalse(Bombing.validTarget(target, 100));
        assertTrue(Bombing.hidden(19.9));
        assertFalse(Bombing.hidden(20));
    }

    // ---------- Ayudas ----------

    private static BattleStack bomber(MissionPhase phase) {
        BattleStack s = stack(SideRole.ATTACKER, 3);
        OrderType order = new OrderType();
        order.setCode(Bombing.ORDER_CODE);
        order.setBehavior(OrderBehavior.BOMBING);
        order.setThrottle(Bombing.MISSION_THROTTLE);
        s.setMissionOrder(order);
        s.setMissionPhase(phase);
        s.setOriginZone(2);
        s.setStatus(phase == MissionPhase.OUTBOUND ? StackStatus.IN_TRANSIT : StackStatus.ON_MISSION);
        return s;
    }

    private static BattleStack stack(SideRole role, int zone) {
        BattleSide side = new BattleSide();
        ReflectionTestUtils.setField(side, "id", role == SideRole.ATTACKER ? 1L : 2L);
        side.setSideRole(role);
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", 3L);
        c.setCode("HEAVY_FIGHTER");
        BattleStack s = new BattleStack();
        ReflectionTestUtils.setField(s, "id", role == SideRole.ATTACKER ? 10L : 20L);
        s.setSide(side);
        s.setShipClass(c);
        s.setZoneIndex(zone);
        s.setShipCount(4);
        s.setFuel(100);
        s.setThrottle(75);
        s.setStatus(StackStatus.IN_POSITION);
        return s;
    }

    private static Weapon weapon(String code) {
        Weapon w = new Weapon();
        w.setCode(code);
        return w;
    }
}
