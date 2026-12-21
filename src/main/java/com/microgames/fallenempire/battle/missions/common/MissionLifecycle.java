package com.microgames.fallenempire.battle.missions.common;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.MissionPhase;
import com.microgames.fallenempire.battle.entities.MovementMode;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.missions.common.MissionOutcome;
import com.microgames.fallenempire.battle.rules.ZoneGeometry;
import com.microgames.fallenempire.battle.mechanics.movement.Movement;
import com.microgames.fallenempire.battle.mechanics.movement.Throttle;
import com.microgames.fallenempire.battle.mechanics.propulsion.Afterburners;
import com.microgames.fallenempire.battle.missions.bombing.Bombing;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Ciclo de vida de una misión (también de las órdenes con viaje): lanzarla, su calendario, cancelarla, sus destinos
 * y avanzarla al final de cada turno hasta terminarla. Dividir y unir grupos: orders.SplitMerge; retiradas: Retreat;
 * posición en el eje: mechanics.movement.Movement; postquemadores: mechanics.propulsion.Afterburners.
 * Pura: solo modifica los objetos que recibe (no usa repositorios), así se prueba sin BD.
 *
 * Calendario de una misión lanzada en el turno T, con viaje de V turnos y estancia de D turnos:
 *   T .. T+V-1       OUTBOUND  (en tránsito: no dispara; o en misión y combatiendo si la orden es ADVANCE)
 *   T+V .. T+V+D-1   ON_STATION (en destino; el grupo actúa desde T+V)
 *   T+V+D .. +V-1    RETURNING (si autoReturn), vuelve a estar libre en T+V+D+V
 * Las llegadas y regresos se aplican al FINAL del turno, así el jugador ve el grupo ya libre al planificar.
 * Las órdenes sin movimiento (V = 0) pasan directamente a ON_STATION durante D turnos.
 * Una orden con movimiento, D = 0 y sin regreso automático (p. ej. Avance) deja el grupo libre en cuanto llega.
 * Mientras viaja, el grupo conserva su zona de ORIGEN guardada y el cambio se aplica al llegar; para el combate
 * cuenta la zona por la que pasa (zoneAt).
 */
public final class MissionLifecycle {

    private MissionLifecycle() {
    }

    // ---------- Misiones ----------

    public static void startMission(BattleStack s, OrderType type, int destinationZone, int travelTurns,
                                    int currentTurn) {
        s.setMissionOrder(type);
        s.setOriginZone(s.getZoneIndex());
        s.setAfterburnerFromTurn(null);
        s.setMissionDetectedAtTurn(null);
        s.setMissionThrottle(null);
        s.setDestinationZone(destinationZone);
        s.setMissionTravelTurns(travelTurns);
        if (travelTurns == 0) {
            s.setMissionPhase(MissionPhase.ON_STATION);
            s.setStatus(StackStatus.ON_MISSION);
            s.setArrivesAtTurn(currentTurn);
            s.setReturnAtTurn(currentTurn + type.getDurationTurns());
        } else {
            s.setMissionPhase(MissionPhase.OUTBOUND);
            // En avance el grupo sigue combatiendo (ON_MISSION); en modo viaje no dispara (IN_TRANSIT).
            s.setStatus(type.getMovementMode() == MovementMode.ADVANCE
                    ? StackStatus.ON_MISSION
                    : StackStatus.IN_TRANSIT);
            s.setArrivesAtTurn(currentTurn + travelTurns);
            s.setReturnAtTurn(null);
        }
    }

    /** Último turno en destino (ida incluida, sin la vuelta): hasta él valen las bonificaciones de destino. */
    public static int stationLastTurn(OrderType type, int travelTurns, int launchTurn) {
        return launchTurn + travelTurns + Math.max(1, type.getDurationTurns()) - 1;
    }

    /** Último turno en que la misión sigue activa: ida, estancia y, si vuelve sola, regreso. Sirve para caducar sus modificadores. */
    public static int missionLastTurn(OrderType type, int travelTurns, int launchTurn) {
        if (travelTurns == 0) {
            return launchTurn + type.getDurationTurns() - 1;
        }
        int back = type.isAutoReturn() ? travelTurns : 0;
        return launchTurn + travelTurns + type.getDurationTurns() + back - 1;
    }

    /**
     * Orden que vuelve sigilosa, a su marcha (el reconocimiento).
     */
    public static boolean stealthyReturn(OrderType order) {
        return Reconnaissance.is(order);
    }

    /**
     * Orden cuya vuelta, cumplida, queda en manos del jugador: empieza con los controles que fija la misión
     * (Reconnaissance.startReturn, Bombing.startReturn) y el jugador puede cambiarlos.
     */
    public static boolean playerControlledReturn(OrderType order) {
        return Reconnaissance.is(order) || Bombing.is(order);
    }

    /** Misión que fija los controles al salir: postquemadores encendidos a mano no cuentan para su viaje. */
    public static boolean locksControlsOnLaunch(OrderType type) {
        return Reconnaissance.is(type) || Bombing.is(type);
    }

    /** Enfriamiento pendiente: la orden se canceló y empieza a enfriarse cuando el grupo termina de retirarse. */
    public static final int COOLDOWN_AFTER_MISSION = Integer.MAX_VALUE;
    /** Un grupo en la ida o en destino puede cancelar su misión replegándose; de vuelta o replegándose, no. */
    public static boolean canCancelMission(BattleStack s) {
        return s.getMissionPhase() == MissionPhase.OUTBOUND || s.getMissionPhase() == MissionPhase.ON_STATION;
    }

    // ---------- Misión cancelada (estado común a todas las misiones) ----------

    /** Marcha a la que vuelve a su origen un grupo con la misión cancelada. */
    public static final int CANCELLED_THROTTLE = 100;

    /** El grupo vuelve a su origen con la misión cancelada (MissionPhase.CANCELLED). */
    public static boolean cancelled(BattleStack s) {
        return s.getMissionPhase() == MissionPhase.CANCELLED;
    }

    /**
     * Cancela la misión de un grupo en la ida o en destino: vuelve a su zona de origen desde donde está, en tránsito,
     * a CANCELLED_THROTTLE. Conserva la orden: su enfriamiento empieza al llegar (advance). Si ya está en su origen,
     * termina en el tick siguiente.
     */
    public static void cancelToOrigin(BattleStack s, int currentTurn, ZoneGeometry geometry) {
        if (!canCancelMission(s) || s.getOriginZone() == null) {
            return;
        }
        int pos = Movement.positionAt(s, currentTurn, geometry);
        s.setZoneIndex(geometry.zoneOf(pos));
        s.setPosition(pos);
        s.setMissionPhase(MissionPhase.CANCELLED);
        s.setStatus(Bombing.is(s.getMissionOrder()) ? StackStatus.ON_MISSION : StackStatus.IN_TRANSIT);   // el bombardeo vuelve libre
        if (Bombing.is(s.getMissionOrder())) {
            s.setThrottle(CANCELLED_THROTTLE);   // sale a esta marcha; el jugador la puede cambiar
        }
        s.setDestinationZone(null);
        s.setReturnAtTurn(null);
        s.setAfterburnerFromTurn(null);
        clearMissionTarget(s);
        int back = Math.max(0, geometry.travelTurnsFrom(pos, s.getOriginZone(), Throttle.speed(s)));
        s.setMissionTravelTurns(back);
        s.setArrivesAtTurn(currentTurn + back);
    }

    /**
     * Destinos que admite una orden desde la zona del grupo: de zoneOffset a maxZoneOffset zonas hacia el enemigo
     * (solo zoneOffset si la orden no deja elegir), sin salir del campo.
     */
    public static List<Integer> missionDestinations(BattleStack s, OrderType type) {
        SideRole role = s.getSide().getSideRole();
        List<Integer> zones = new ArrayList<>();
        for (int offset = type.getZoneOffset(); offset <= Math.max(type.getZoneOffset(), type.getMaxZoneOffset());
             offset++) {
            int zone = BattleRules.destinationZone(role, s.getZoneIndex(), offset);
            if (BattleRules.isValidZone(zone)) {
                zones.add(zone);
            }
        }
        return zones;
    }

    /** La orden deja elegir el destino entre varias zonas. */
    public static boolean hasDestinationChoice(OrderType type) {
        return type.getMaxZoneOffset() > type.getZoneOffset();
    }

    /** Destino de la misión: la zona elegida si la orden lo permite y es válida; si no, la de su desplazamiento. */
    public static int missionDestination(BattleStack s, OrderType type, Integer chosenZone) {
        if (hasDestinationChoice(type) && chosenZone != null && missionDestinations(s, type).contains(chosenZone)) {
            return chosenZone;
        }
        return BattleRules.destinationZone(s.getSide().getSideRole(), s.getZoneIndex(), type.getZoneOffset());
    }

    /** Avanza la misión al terminar un turno. nextTurn = primer turno del siguiente ciclo. */
    public static MissionOutcome advance(BattleStack s, int nextTurn) {
        return advance(s, nextTurn, null);
    }

    /**
     * Avanza la misión. geometry: con ella, la vuelta se calcula a la velocidad de los postquemadores (o a su marcha,
     * si vuelve sigilosa); sin ella, al ritmo de la ida.
     */
    public static MissionOutcome advance(BattleStack s, int nextTurn, ZoneGeometry geometry) {
        switch (s.getMissionPhase()) {
            case OUTBOUND:
                if (nextTurn >= s.getArrivesAtTurn()) {
                    s.setZoneIndex(s.getDestinationZone());
                    OrderType arrived = s.getMissionOrder();
                    // Sin estancia ni regreso (Avance): el grupo queda libre en el destino nada más llegar.
                    if (arrived != null && arrived.getDurationTurns() <= 0 && !arrived.isAutoReturn()) {
                        return finish(s);
                    }
                    s.setStatus(StackStatus.ON_MISSION);
                    s.setMissionPhase(MissionPhase.ON_STATION);
                    s.setReturnAtTurn(s.getArrivesAtTurn() + s.getMissionOrder().getDurationTurns());
                    return MissionOutcome.arrived();
                }
                return MissionOutcome.none();

            case ON_STATION:
                if (nextTurn >= s.getReturnAtTurn()) {
                    OrderType order = s.getMissionOrder();
                    boolean mustReturn = order != null && order.isAutoReturn()
                            && s.getMissionTravelTurns() > 0
                            && s.getOriginZone() != null
                            && s.getOriginZone() != s.getZoneIndex();
                    if (mustReturn) {
                        // Misión cumplida: vuelve con los postquemadores encendidos (más velocidad y más firma), salvo
                        // el reconocimiento, que vuelve sigiloso a su marcha.
                        int back = s.getMissionTravelTurns();
                        if (geometry != null) {
                            back = geometry.travelTurnsFrom(Movement.position(s, geometry), s.getOriginZone(),
                                    stealthyReturn(order) ? Throttle.travelSpeed(s) : Afterburners.afterburnerSpeed(s));
                            s.setMissionTravelTurns(back);
                        }
                        s.setMissionPhase(MissionPhase.RETURNING);
                        // Las misiones que combaten (MovementMode.ADVANCE) y el bombardeo vuelven combatiendo; las demás, en tránsito.
                        s.setStatus(order.getMovementMode() == MovementMode.ADVANCE || Bombing.is(order)
                                ? StackStatus.ON_MISSION : StackStatus.IN_TRANSIT);
                        s.setArrivesAtTurn(nextTurn + back);
                        s.setReturnAtTurn(null);
                        return MissionOutcome.returnStarted();
                    }
                    return finish(s);
                }
                return MissionOutcome.none();

            case RETURNING:
            case CANCELLED:   // la misión cancelada termina al llegar a su origen (con el enfriamiento de su orden)
                if (nextTurn >= s.getArrivesAtTurn()) {
                    s.setZoneIndex(s.getOriginZone());
                    return finish(s);
                }
                return MissionOutcome.none();

            default:
                return MissionOutcome.none();
        }
    }

    public static MissionOutcome finish(BattleStack s) {
        OrderType done = s.getMissionOrder();
        clearMission(s);
        return MissionOutcome.finished(done);
    }

    /** Sin objetivo de misión (la pista Objetivo queda libre) ni detección. */
    public static void clearMissionTarget(BattleStack s) {
        s.setMissionTargetId(null);
        s.setMissionDetectedAtTurn(null);
    }

    public static void clearMission(BattleStack s) {
        clearMissionTarget(s);
        s.setMissionPhase(MissionPhase.NONE);
        s.setAfterburnerFromTurn(null);
        s.setMissionThrottle(null);
        s.setStatus(StackStatus.IN_POSITION);
        s.setMissionOrder(null);
        s.setMissionTravelTurns(0);
        s.setOriginZone(null);
        s.setDestinationZone(null);
        s.setArrivesAtTurn(null);
        s.setReturnAtTurn(null);
    }
}
