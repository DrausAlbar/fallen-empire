package com.microgames.fallenempire.battle.mechanics.movement;

import com.microgames.fallenempire.battle.rules.ZoneGeometry;
import com.microgames.fallenempire.battle.entities.BattleStack;

/**
 * Dónde está un grupo en el eje: zona y posición en cada turno, si viaja y hacia dónde, proporcional al tiempo de viaje (ZoneGeometry).
 */
public final class Movement {

    private Movement() {
    }

    /**
     * Zona por la que pasa el grupo en el turno dado. Fuera de un viaje es su zoneIndex. En la ida y en la vuelta
     * avanza de forma proporcional al tiempo de viaje, redondeando: pasa a la zona siguiente al llevar recorrida la mitad
     * del tramo (un viaje de 3 turnos a la zona contigua cuenta en la nueva desde el tercero). Así se ve avanzar y un
     * grupo que cruza zonas con enemigos recibe fuego de paso. La zona guardada no cambia hasta la llegada.
     */
    public static int zoneAt(BattleStack s, int turn) {
        if (s.getMissionPhase() == null) {
            return s.getZoneIndex();
        }
        if (travelLeg(s) != null) {
            return ZoneGeometry.STANDARD.zoneOf(positionAt(s, turn));
        }
        Integer to = switch (s.getMissionPhase()) {
            case OUTBOUND -> s.getDestinationZone();
            case RETURNING, CANCELLED -> s.getOriginZone();
            default -> null;
        };
        int travel = s.getMissionTravelTurns();
        if (to == null || travel <= 0 || s.getArrivesAtTurn() == null) {
            return s.getZoneIndex();
        }
        int elapsed = Math.max(0, Math.min(travel, travel - (s.getArrivesAtTurn() - turn)));
        int from = s.getZoneIndex();
        int zones = Math.abs(to - from);
        int done = (2 * zones * elapsed + travel) / (2 * travel);   // zonas recorridas, redondeando a la mitad
        return from + Integer.signum(to - from) * done;
    }

    /** Posición del grupo en el eje cuando está quieto (o al empezar el tramo de viaje en curso). */
    public static int position(BattleStack s) {
        return position(s, ZoneGeometry.STANDARD);
    }

    public static int position(BattleStack s, ZoneGeometry g) {
        return s.getPosition() != null ? s.getPosition() : g.center(s.getZoneIndex());
    }

    /** Está viajando (ida o vuelta de una misión, o una retirada): no está parado en una zona. */
    public static boolean traveling(BattleStack s) {
        return travelLeg(s) != null;
    }

    /** Zona hacia la que viaja ahora (destino de la misión o vuelta a su origen); null si no viaja. */
    public static Integer heading(BattleStack s) {
        return travelLeg(s);
    }

    /** Zona hacia la que viaja en el tramo en curso (ida o vuelta), o null si no viaja. */
    public static Integer travelLeg(BattleStack s) {
        if (s.getMissionPhase() == null || s.getMissionTravelTurns() <= 0 || s.getArrivesAtTurn() == null) {
            return null;
        }
        return switch (s.getMissionPhase()) {
            case OUTBOUND -> s.getDestinationZone();
            case RETURNING, CANCELLED -> s.getOriginZone();
            default -> null;
        };
    }

    /**
     * Posición en el eje en ese turno: en viaje, en línea recta de donde salió al centro de su destino, según lo
     * recorrido; quieto, la suya.
     */
    public static int positionAt(BattleStack s, int turn) {
        return positionAt(s, turn, ZoneGeometry.STANDARD);
    }

    public static int positionAt(BattleStack s, int turn, ZoneGeometry g) {
        Integer to = travelLeg(s);
        if (to == null) {
            return position(s, g);
        }
        int travel = s.getMissionTravelTurns();
        int elapsed = travel - (s.getArrivesAtTurn() - turn);
        return g.positionAt(position(s, g), to, elapsed, travel);
    }

}
