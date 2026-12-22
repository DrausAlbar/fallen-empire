package com.microgames.fallenempire.victory.rules;

import com.microgames.fallenempire.game.rules.ImperialCalendar;

/** Puntos de sector y fin del tiempo (docs/plan-colonias.md 9.3). Puras. */
public final class PointsRules {

    /** Puntos que da cada sector dominado en cada pulso (borrador). */
    public static final long SECTOR_POINTS_PER_PULSE = 1;

    private PointsRules() {
    }

    /** Si se ha acabado el tiempo de la partida. */
    public static boolean timeUp(long now, int durationCycles) {
        return now >= (long) durationCycles * ImperialCalendar.CYCLE_SECONDS;
    }
}