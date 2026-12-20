package com.microgames.fallenempire.battle.config;

import com.microgames.fallenempire.battle.entities.ShipClass;

/**
 * Valor (coste) de una clase: la firma es la referencia, corregida por lo rápida y lo ágil que es. Cada pieza en su
 * función para poder cambiarla sola. Referencia: el crucero (velocidad 55, maniobrabilidad 1) vale 1,15 × su firma.
 * Ejemplos: caza ligero (120, velocidad 158, maniobrabilidad 10) ≈ 226; acorazado (14600, 37, 0,75) ≈ 14800.
 */
public final class ShipValue {

    /** Puntos de valor por punto de firma, con velocidad y maniobrabilidad de referencia. */
    public static final double PER_SIGNATURE = 1.15;
    /** Velocidad de referencia (la del crucero): ni sube ni baja el valor. */
    public static final double REFERENCE_SPEED = 55;
    /** Cuánto pesa la velocidad: el doble de velocidad, ×2^0,25 = ×1,19 de valor. */
    public static final double SPEED_EXPONENT = 0.25;
    /** Maniobrabilidad de referencia (la del crucero). */
    public static final double REFERENCE_MANEUVERABILITY = 1.0;
    /** Cuánto pesa la maniobrabilidad: el doble, ×2^0,1 = ×1,07 de valor. */
    public static final double MANEUVERABILITY_EXPONENT = 0.1;
    /** Mínimo para las cuentas (una clase sin velocidad o sin maniobrabilidad no vale 0). */
    private static final double MIN_FACTOR_INPUT = 0.05;

    private ShipValue() {
    }

    public static double of(ShipClass c) {
        return value(c.getSignature(), c.getSpeed(), c.getManeuverability());
    }

    /** Valor redondeado a 1 decimal: firma × puntos por firma × factor de velocidad × factor de maniobrabilidad. */
    public static double value(double signature, double speed, double maneuverability) {
        double v = Math.max(0, signature) * PER_SIGNATURE * speedFactor(speed) * maneuverabilityFactor(maneuverability);
        return Math.round(v * 10) / 10.0;
    }

    public static double speedFactor(double speed) {
        return Math.pow(Math.max(MIN_FACTOR_INPUT, speed) / REFERENCE_SPEED, SPEED_EXPONENT);
    }

    public static double maneuverabilityFactor(double maneuverability) {
        return Math.pow(Math.max(MIN_FACTOR_INPUT, maneuverability) / REFERENCE_MANEUVERABILITY,
                MANEUVERABILITY_EXPONENT);
    }
}
