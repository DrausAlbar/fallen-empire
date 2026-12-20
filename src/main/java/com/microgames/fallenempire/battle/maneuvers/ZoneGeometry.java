package com.microgames.fallenempire.battle.maneuvers;

import java.util.List;

import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * El campo de batalla como eje continuo: 0 a BattleRules.AXIS_LENGTH (3000), partido en las 9 zonas con los anchos de
 * BattleRules.ZONE_WIDTHS. Cada grupo tiene su posición entera en el eje (BattleStack.position; sin ella, el centro de
 * su zona) y los viajes van al centro de la zona de destino. Pura, sin BD.
 */
public final class ZoneGeometry {

    /** La geometría de las batallas: los anchos de BattleRules y sus velocidades de viaje. */
    public static final ZoneGeometry STANDARD = fromWidths(BattleRules.ZONE_WIDTHS, BattleRules.TRAVEL_SPEED_FACTOR);

    /** Inicio de cada zona en el eje (la zona i va de start[i] a start[i + 1]). */
    private final int[] start;
    /** Centro de cada zona: el destino de los viajes. */
    private final int[] center;
    /** Unidades del eje que recorre por tick cada punto de velocidad. */
    private final double speedFactor;

    private ZoneGeometry(int[] start, int[] center, double speedFactor) {
        this.start = start;
        this.center = center;
        this.speedFactor = speedFactor;
    }

    /** Zonas con los anchos dados, una detrás de otra desde 0. */
    public static ZoneGeometry fromWidths(int[] widths, double speedFactor) {
        int[] start = new int[widths.length + 1];
        int[] center = new int[widths.length];
        for (int i = 0; i < widths.length; i++) {
            start[i + 1] = start[i] + widths[i];
            center[i] = start[i] + widths[i] / 2;
        }
        return new ZoneGeometry(start, center, speedFactor);
    }

    /**
     * Atajo para tests: distancia entre los centros de cada zona y la anterior (el primer valor se ignora), con
     * velocidad sin escalar (1 unidad por punto de velocidad).
     */
    public static ZoneGeometry of(int... unitsFromPrevious) {
        int n = unitsFromPrevious.length;
        int[] center = new int[n];
        for (int i = 1; i < n; i++) {
            center[i] = center[i - 1] + unitsFromPrevious[i];
        }
        int[] start = new int[n + 1];
        for (int i = 1; i < n; i++) {
            start[i] = (center[i - 1] + center[i]) / 2;   // frontera a mitad de camino entre centros
        }
        start[0] = Integer.MIN_VALUE / 2;
        start[n] = Integer.MAX_VALUE / 2;
        return new ZoneGeometry(start, center, 1.0);
    }

    public int zoneCount() {
        return center.length;
    }

    /** Inicio de la zona en el eje (su frontera con la anterior). */
    public int start(int zone) {
        return start[zone];
    }

    /** Fin de la zona en el eje (su frontera con la siguiente). */
    public int end(int zone) {
        return start[zone + 1];
    }

    /** Centro de la zona: donde terminan los viajes. */
    public int center(int zone) {
        return center[zone];
    }

    /** Zona que contiene la posición (las fronteras son de la zona siguiente; fuera del eje, la del extremo). */
    public int zoneOf(int position) {
        for (int i = center.length - 1; i > 0; i--) {
            if (position >= start[i]) {
                return i;
            }
        }
        return 0;
    }

    /** Distancia entre los centros de dos zonas. */
    public int distance(int fromZone, int toZone) {
        return Math.abs(center[toZone] - center[fromZone]);
    }

    /** Ticks de viaje entre los centros de dos zonas: 0 si es la misma; si no, redondeo hacia arriba y mínimo 1. */
    public int travelTurns(int fromZone, int toZone, int speed) {
        if (fromZone == toZone) {
            return 0;
        }
        return travelTurnsFrom(center[fromZone], toZone, speed);
    }

    /** Ticks de viaje desde una posición del eje hasta el centro de una zona (0 si ya está en él). */
    public int travelTurnsFrom(int position, int toZone, int speed) {
        int units = Math.abs(center[toZone] - position);
        if (units == 0) {
            return 0;
        }
        if (speed <= 0) {
            throw new IllegalArgumentException("La velocidad debe ser positiva");
        }
        return Math.max(1, (int) Math.ceil(units / (speed * speedFactor)));
    }

    /** Posición tras recorrer elapsed de los travel ticks de un viaje de from al centro de toZone (en línea recta). */
    public int positionAt(int from, int toZone, int elapsed, int travel) {
        if (travel <= 0) {
            return center[toZone];
        }
        int e = Math.max(0, Math.min(travel, elapsed));
        return from + (int) Math.round((double) (center[toZone] - from) * e / travel);
    }
}
