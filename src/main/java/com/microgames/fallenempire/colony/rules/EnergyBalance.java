package com.microgames.fallenempire.colony.rules;

import java.util.List;

/**
 * Balance de energía de una colonia (docs/plan-colonias.md 6.3): las plantas generan (por nivel, con el factor solar
 * de la estrella) y los demás edificios consumen. La energía no se guarda ni se transporta. Con déficit, la producción
 * de la colonia rinde en proporción (paso 4.5).
 */
public record EnergyBalance(int produced, int consumed) {

    /** Energía por nivel de un edificio y su nivel. */
    public record Source(int energyPerLevel, int level) {
    }

    public static EnergyBalance of(List<Source> buildings, int solarPercent) {
        int produced = 0;
        int consumed = 0;
        for (Source s : buildings) {
            int e = s.energyPerLevel() * s.level();
            if (e > 0) {
                produced += e * solarPercent / 100;
            } else {
                consumed -= e;
            }
        }
        return new EnergyBalance(produced, consumed);
    }

    public int net() {
        return produced - consumed;
    }

    /** Fracción de la demanda cubierta (1 si sobra o no hay demanda). */
    public double coverage() {
        return consumed == 0 ? 1.0 : Math.min(1.0, (double) produced / consumed);
    }
}