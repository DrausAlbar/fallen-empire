package com.microgames.fallenempire.fleet.rules;

import java.util.Collection;

/**
 * Tiempo de viaje (docs/plan-colonias.md 6.4): la flota va a la velocidad de su nave más lenta (la velocidad de la
 * clase de nave del catálogo de batalla). Borrador: un crucero (velocidad 55) cruza una ruta de 600 unidades en unas 2
 * jornadas; un caza ligero (158), en menos de una.
 */
public final class TravelRules {

    /** Segundos de juego por unidad de mapa a velocidad 1. */
    public static final double SECONDS_PER_UNIT_AT_SPEED_1 = 660;
    /** Ningún tramo dura menos (un pulso). */
    public static final long MIN_LEG_SECONDS = 600;

    private TravelRules() {
    }

    /** Velocidad de una flota: la de su nave más lenta (0 si no tiene naves). */
    public static int fleetSpeed(Collection<Integer> shipSpeeds) {
        return shipSpeeds.stream().mapToInt(Integer::intValue).min().orElse(0);
    }

    /** Segundos de juego de un tramo de esa longitud a esa velocidad. */
    public static long legSeconds(double length, int speed) {
        if (speed <= 0) {
            throw new IllegalArgumentException("Una flota sin velocidad no viaja.");
        }
        return Math.max(MIN_LEG_SECONDS, Math.round(length * SECONDS_PER_UNIT_AT_SPEED_1 / speed));
    }

    /** Lo que lleva recorrido del tramo (0 a 1). */
    public static double progress(long startAt, long endAt, long now) {
        if (endAt <= startAt) {
            return 1;
        }
        return Math.max(0, Math.min(1, (double) (now - startAt) / (endAt - startAt)));
    }
}