package com.microgames.fallenempire.victory.rules;

import java.util.Map;

import com.microgames.fallenempire.colony.rules.Workforce;

/**
 * Poder político y control (docs/plan-colonias.md 6.8 y paso 9.2): cada sistema suma el poder de las colonias
 * (población y edificios), de la base estelar y de las flotas paradas de cada jugador. El sistema es de quien tenga
 * más poder (sin empate); el sector, de quien tenga más de la mitad del poder del sector. Números de borrador. Puras.
 */
public final class ControlRules {

    public static final double COLONY_POWER = 10;
    /** Por cada grupo de población (colony.rules.Workforce). */
    public static final double POWER_PER_GROUP = 0.2;
    public static final double POWER_PER_BUILDING_LEVEL = 1;
    public static final double BASE_POWER_PER_LEVEL = 50;
    public static final double POWER_PER_1000_FLEET_VALUE = 1;
    /** Parte del poder del sector que hace falta para dominarlo (estrictamente más). */
    public static final double MAJORITY_SHARE = 0.5;

    private ControlRules() {
    }

    public static double colonyPower(double population, int buildingLevels) {
        return COLONY_POWER + Math.max(0, population) / Workforce.GROUP_SIZE * POWER_PER_GROUP
                + Math.max(0, buildingLevels) * POWER_PER_BUILDING_LEVEL;
    }

    public static double basePower(int level) {
        return Math.max(0, level) * BASE_POWER_PER_LEVEL;
    }

    public static double fleetPower(double value) {
        return Math.max(0, value) / 1000 * POWER_PER_1000_FLEET_VALUE;
    }

    /** Quien tiene más poder, sin empate y con poder positivo; si no, null. */
    public static Long leader(Map<Long, Double> power) {
        Long best = null;
        double top = 0;
        boolean tie = false;
        for (Map.Entry<Long, Double> e : power.entrySet()) {
            if (e.getValue() > top) {
                best = e.getKey();
                top = e.getValue();
                tie = false;
            } else if (e.getValue() == top && top > 0) {
                tie = true;
            }
        }
        return tie ? null : best;
    }

    /** Quien tiene más de la mitad del poder; si nadie, null. */
    public static Long majority(Map<Long, Double> power) {
        double total = power.values().stream().mapToDouble(Double::doubleValue).sum();
        if (total <= 0) {
            return null;
        }
        for (Map.Entry<Long, Double> e : power.entrySet()) {
            if (e.getValue() / total > MAJORITY_SHARE) {
                return e.getKey();
            }
        }
        return null;
    }
}