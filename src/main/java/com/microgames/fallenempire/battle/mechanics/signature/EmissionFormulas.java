package com.microgames.fallenempire.battle.mechanics.signature;

import com.microgames.fallenempire.battle.combat.IntelFormulas;

/**
 * Emisiones de un grupo, lo que oye el sensor pasivo (IntelFormulas, canal pasivo). Funciones puras; constantes
 * PROVISIONALES (docs/diseno-sensores.md).
 *
 *  - Térmica: la de sus propulsores. Por nave, 100 × (empuje / 300)^1,5 (crece más que el empuje: muchos cazas no
 *    igualan a un acorazado), × la marcha (marcha / crucero, con un suelo por el calor de la nave parada) o × los
 *    postquemadores encendidos.
 *  - Electrónica: la de su radar encendido. Por nave, la emisión del sensor × su potencia efectiva; la misma en una nave
 *    grande o pequeña. En Pasivo, 0.
 *
 * Las dos se juntan por grupo como la firma (IntelFormulas.groupFactor: ×1,6 al doblar las naves).
 */
public final class EmissionFormulas {

    /** Emisión térmica por nave con el empuje de referencia, a crucero. */
    public static final double THERMAL_BASE = 100.0;
    /** Empuje de referencia (un propulsor ligero estándar). */
    public static final double THRUST_REFERENCE = 300.0;
    /** Exponente del empuje: el doble de empuje, ×2,8 de térmica. */
    public static final double THERMAL_THRUST_EXPONENT = 1.5;
    /** Suelo de la marcha: aun parada, la nave emite este tanto de su calor a crucero. */
    public static final double THROTTLE_THERMAL_FLOOR = 0.2;

    private EmissionFormulas() {
    }

    /** Térmica por nave a crucero según el empuje total de sus propulsores. 0 sin propulsión. */
    public static double thermalFromThrust(double thrust) {
        if (thrust <= 0) {
            return 0;
        }
        return THERMAL_BASE * Math.pow(thrust / THRUST_REFERENCE, THERMAL_THRUST_EXPONENT);
    }

    /** Multiplicador de la marcha sobre la térmica: marcha / crucero, como poco THROTTLE_THERMAL_FLOOR. */
    public static double throttleFactor(double throttle, double cruiseThrottle) {
        if (cruiseThrottle <= 0) {
            return 1.0;
        }
        return Math.max(THROTTLE_THERMAL_FLOOR, throttle / cruiseThrottle);
    }

    /** Térmica del grupo: por nave × movimiento (marcha o postquemadores) × modificadores × factor de naves. */
    public static double groupThermal(double perShip, double motion, double modifiers, int ships) {
        return Math.max(0, perShip) * Math.max(0, motion) * Math.max(0, modifiers) * IntelFormulas.groupFactor(ships);
    }

    /**
     * Electrónica del grupo: emisión del radar por nave × emisión del modo (0 en Pasivo) × potencia efectiva ×
     * modificadores × factor de naves.
     */
    public static double groupElectronic(double perShip, double modeEmission, double power, double modifiers,
                                         int ships) {
        return Math.max(0, perShip) * Math.max(0, modeEmission) * Math.max(0, power) * Math.max(0, modifiers)
                * IntelFormulas.groupFactor(ships);
    }
}
