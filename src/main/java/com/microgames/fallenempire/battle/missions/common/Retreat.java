package com.microgames.fallenempire.battle.missions.common;

import com.microgames.fallenempire.battle.rules.ZoneGeometry;
import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import com.microgames.fallenempire.battle.mechanics.propulsion.Afterburners;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import java.util.ArrayList;
import java.util.List;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.missions.common.MissionLifecycle;

/**
 * Retiradas de un grupo: la de emergencia (orden Retirada o misión fracasada, en tránsito y con los postquemadores) y el repliegue controlado (sigue combatiendo a su velocidad normal); sus zonas de destino, sus tiempos y el castigo de enfriamiento.
 */
public final class Retreat {

    private Retreat() {
    }

    /** Velocidad del repliegue controlado (FALL_BACK) respecto a la de la clase: sin castigo. */
    public static final double CONTROLLED_RETREAT_SPEED = 1.0;

    /**
     * Retirada (orden WITHDRAW o misión fallida): cancela la misión y el grupo se retira a la zona ANTERIOR a su
     * origen (una hacia su propio lado; si el origen es su reserva, al propio origen), a toda velocidad, en tránsito
     * (no dispara; evasión alta, firma baja y defensas contra misiles). El tiempo cuenta la distancia: en la ida, lo ya
     * viajado más el tramo del origen a la zona de retirada; en destino, el trayecto completo desde allí. Si ya está en
     * esa zona, la misión termina en el sitio. El enfriamiento de la orden cancelada empieza al terminar de retirarse
     * (OrderExecutionService.cooldownWhenStopped).
     * Si ya volvía, no hace nada.
     */
    public static void cancelMission(BattleStack s, int currentTurn, ZoneGeometry geometry) {
        cancelMission(s, defaultRetreatZone(s), currentTurn, geometry);
    }

    /**
     * Repliegue de un grupo en misión hacia la zona elegida (la de repliegue por defecto o una más atrasada).
     * En la ida cuenta lo ya viajado más el tramo del origen al destino; en destino, el trayecto desde allí.
     * El viaje de vuelta parte de la zona por la que pasa ahora el grupo.
     */
    public static void cancelMission(BattleStack s, int destination, int currentTurn, ZoneGeometry geometry) {
        MissionPhase phase = s.getMissionPhase();
        if (phase == null || phase == MissionPhase.NONE) {
            return;
        }
        int pos = Movement.positionAt(s, currentTurn, geometry);
        int back = retreatTurns(s, destination, currentTurn, geometry);
        if (back <= 0) {
            MissionLifecycle.clearMission(s);
            return;
        }
        s.setZoneIndex(geometry.zoneOf(pos));
        s.setPosition(pos);
        beginRetreat(s, destination, back, currentTurn, false);
    }

    /**
     * Repliegue controlado de un grupo en posición hacia una zona de su retaguardia: se aleja zona a zona (zoneAt)
     * a su velocidad normal y sigue combatiendo con normalidad (sin las ventajas del viaje). No se puede cancelar.
     */
    public static void retreat(BattleStack s, int destination, int currentTurn, ZoneGeometry geometry) {
        int back = controlledRetreatTurns(s, destination, geometry);
        if (back <= 0) {
            return;
        }
        beginRetreat(s, destination, back, currentTurn, true);
    }

    /** Turnos del repliegue controlado desde la zona del grupo: a su velocidad normal (CONTROLLED_RETREAT_SPEED). */
    public static int controlledRetreatTurns(BattleStack s, int destination, ZoneGeometry geometry) {
        int speed = Math.max(1, (int) Math.floor(Throttle.speed(s) * CONTROLLED_RETREAT_SPEED));
        return geometry.travelTurnsFrom(Movement.position(s, geometry), destination, speed);
    }

    /**
     * Turnos que tarda el repliegue a la zona dada. En posición o en destino, el trayecto desde donde está; en la
     * ida de una misión, lo ya viajado más el tramo del origen a la zona.
     */
    public static int retreatTurns(BattleStack s, int destination, int currentTurn, ZoneGeometry geometry) {
        int speed = withdrawSpeed(s);
        // Desde el punto del eje donde está ahora (en viaje, el que lleva recorrido).
        return geometry.travelTurnsFrom(Movement.positionAt(s, currentTurn, geometry), destination, speed);
    }

    /** Velocidad de la retirada de emergencia: con los postquemadores encendidos (la de sus propulsores). */
    public static int withdrawSpeed(BattleStack s) {
        return Afterburners.afterburnerSpeed(s);
    }

    /** fighting: repliegue controlado (sigue combatiendo, ON_MISSION); si no, retirada en tránsito (IN_TRANSIT). */
    public static void beginRetreat(BattleStack s, int destination, int travelTurns, int currentTurn,
                                     boolean fighting) {
        s.setOriginZone(destination);            // al llegar, el grupo queda en la zona de repliegue
        s.setDestinationZone(null);
        s.setMissionTravelTurns(travelTurns);    // duración de este viaje: sirve para saber por dónde va
        s.setMissionOrder(null);                 // el enfriamiento de la orden cancelada lo lleva cooldownWhenStopped
        MissionLifecycle.clearMissionTarget(s);
        s.setMissionPhase(MissionPhase.RETURNING);
        s.setStatus(fighting ? StackStatus.ON_MISSION : StackStatus.IN_TRANSIT);
        s.setArrivesAtTurn(currentTurn + travelTurns);
        s.setReturnAtTurn(null);
    }

    /** Turnos de enfriamiento que suma la retirada de emergencia a todas las órdenes del grupo, salvo el repliegue. */
    public static final int WITHDRAW_ORDER_PENALTY_TURNS = 1;

    /**
     * Retirada de emergencia en curso: la orden Retirada o una misión fracasada. Vuelve
     * en tránsito y sin orden (el repliegue controlado también va sin orden, pero combatiendo, ON_MISSION).
     */
    public static boolean inEmergencyWithdrawal(BattleStack s) {
        return s.getMissionPhase() == MissionPhase.RETURNING && s.getMissionOrder() == null
                && s.getStatus() == StackStatus.IN_TRANSIT;
    }

    /**
     * Zona de repliegue más adelantada que se puede elegir: en misión (también de vuelta), la anterior a su origen; en posición, la
     * anterior a la suya (si ya está en su reserva, la propia reserva, que no es un repliegue válido).
     */
    public static int defaultRetreatZone(BattleStack s) {
        boolean inMission = MissionLifecycle.canCancelMission(s) || s.getMissionPhase() == MissionPhase.RETURNING || MissionLifecycle.cancelled(s);
        int reference = inMission && s.getOriginZone() != null ? s.getOriginZone() : s.getZoneIndex();
        return fallbackZone(s.getSide().getSideRole(), reference);
    }

    /** Zonas de repliegue que puede elegir el grupo, de la más adelantada a su reserva. Vacía si no puede. */
    public static List<Integer> retreatZones(BattleStack s) {
        SideRole role = s.getSide().getSideRole();
        int nearest = defaultRetreatZone(s);
        List<Integer> zones = new ArrayList<>();
        if (!MissionLifecycle.canCancelMission(s) && nearest == s.getZoneIndex()) {
            return zones;   // en posición y ya en su reserva: no hay retaguardia
        }
        for (int depth = BattleRules.depth(role, nearest); depth >= 0; depth--) {
            zones.add(role == SideRole.ATTACKER ? depth : BattleRules.LAST_ZONE - depth);
        }
        return zones;
    }

    public static boolean isValidRetreatZone(BattleStack s, Integer zone) {
        return zone != null && retreatZones(s).contains(zone);
    }

    /** Zona de repliegue: una hacia el propio lado desde el origen, sin salir del campo. */
    public static int fallbackZone(SideRole role, int origin) {
        int zone = BattleRules.destinationZone(role, origin, -1);
        return BattleRules.isValidZone(zone) ? zone : origin;
    }

}
