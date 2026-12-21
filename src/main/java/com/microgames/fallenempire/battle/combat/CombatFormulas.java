package com.microgames.fallenempire.battle.combat;

import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Constantes y fórmulas del combate. TODOS los números son PROVISIONALES: se ajustarán con el simulador de equilibrio.
 * Son funciones puras, fáciles de probar y de cambiar sin tocar el motor.
 */
public final class CombatFormulas {

    // La inteligencia sobre cada grupo enemigo está en IntelFormulas e IntelLevel.

    // Disparo
    public static final double MAX_HIT_CHANCE = 0.95;
    // Blindaje: solo actúa sobre esta parte del daño de cada impacto; el resto entra siempre
    public static final double ARMOR_AFFECTED_SHARE = 0.8;
    // Distancia: para el esquive y la idea de "cerca / lejos" se cuenta en pasos de este tamaño (el eje / 9 zonas)
    public static final double DISTANCE_STEP_UNITS = BattleRules.AXIS_LENGTH / 9.0;

    // Grupos en tránsito: se ven menos (esquivan según su velocidad real, sin multiplicador)
    public static final double TRANSIT_SIGNATURE_MULTIPLIER = 0.5;

    // Inteligencia sobre el blanco en la puntería: recta de ×MIN_INTEL_ACCURACY en Posicionando (40) a
    // ×MAX_INTEL_ACCURACY en Completado (95); por debajo, el mínimo (PROVISIONAL)
    public static final double MIN_INTEL_ACCURACY = 0.6;
    public static final double MAX_INTEL_ACCURACY = 1.1;

    // Inteligencia sobre el blanco en la fijación: con 0 se fija al 40 %, con Completado (95) al 125 %
    public static final double MIN_INTEL_LOCK = 0.4;
    public static final double MAX_INTEL_LOCK = 1.25;

    // Tamaño contra resolución: contra una nave del tamaño (firma de serie) de la resolución del arma acierta el 75 %
    // (1 / (1 + SIGNATURE_SCALE)); la pendiente es SIGNATURE_EXPONENT (la mitad deja el 43 %; más grande, hasta 1)
    public static final double SIGNATURE_SCALE = 1.0 / 3.0;
    public static final double SIGNATURE_EXPONENT = 2.0;

    // Firma del grupo contra la firma mínima del arma: (firma / mínima)^SIGNATURE_BONUS_EXPONENT, entre
    // SIGNATURE_BONUS_MIN y SIGNATURE_BONUS_MAX (PROVISIONAL). Firma física (tamaño y naves: impactGroupFactor), más fácil
    public static final double SIGNATURE_BONUS_EXPONENT = 0.5;
    public static final double SIGNATURE_BONUS_MIN = 0.5;
    public static final double SIGNATURE_BONUS_MAX = 1.5;
    /**
     * Firma del grupo para el impacto: firma física de la nave × (n / referencia)^0,5. Con las naves de referencia de
     * su tamaño, la de una nave; 4 veces más naves, el doble. Es la escala con la que se calibró la firma mínima de
     * las armas (la detección usa otra: IntelFormulas.groupFactor).
     */
    public static final double IMPACT_GROUP_EXPONENT = 0.5;
    public static final int GROUP_REFERENCE_SMALL = 10;
    public static final int GROUP_REFERENCE_MEDIUM = 5;
    public static final int GROUP_REFERENCE_LARGE = 2;

    // Bengalas: cuanto más lejos se lanza el misil, más fácil es desviarlo. A esta distancia (unidades del eje) llegan
    // a su máximo; lanzado a quemarropa rinden solo esta fracción.
    public static final double MISSILE_DEFENSE_FULL_DISTANCE = 700;
    public static final double MISSILE_DEFENSE_CLOSE_FACTOR = 2.0 / 3.0;
    // Antiaéreo: probabilidad de derribar el misil en cada intento. Los intentos salen del vuelo simulado
    // (interceptAttempts): uno al lanzarse y otro por cada tick entero de vuelo
    public static final double INTERCEPT_ATTEMPT_CHANCE = 0.3;
    // Velocidad de referencia de los misiles para las bengalas (la del torpedo, en unidades por tick): uno más rápido
    // es más difícil de desviar (referencia / velocidad), uno más lento, más fácil; con tope MISSILE_SPEED_MAX_FACTOR
    public static final double MISSILE_REFERENCE_SPEED = 250;
    public static final double MISSILE_SPEED_MAX_FACTOR = 2.0;
    // Un misil (arma interceptable) que pasa las defensas impacta con esta probabilidad: su riesgo es la intercepción
    public static final double MISSILE_HIT_CHANCE = 1.0;

    // Elección de blanco: el tamaño que prefiere el arma (su prioridad de objetivo) vale más
    public static final double PREFERRED_TARGET_WEIGHT = 1.5;

    // Escudo: con escudo en pie, esta parte de cada impacto va al escudo (reducida por su dureza) y el resto
    // (SHIELD_BLEED_SHARE) pasa siempre al casco, donde actúa el blindaje
    public static final double SHIELD_AFFECTED_SHARE = 0.8;
    public static final double SHIELD_BLEED_SHARE = 1 - SHIELD_AFFECTED_SHARE;

    // Fuego focalizado y disperso: esta fracción de las naves que disparan (redondeando hacia abajo) concentra sus
    // armas en una nave cada vez; el resto dispara cada impacto contra una nave al azar del grupo blanco.
    public static final double FOCUS_FRACTION = 0.2;

    // Recursos del bando
    public static final int COMMAND_POINTS_PER_ROUND = 1;

    private CombatFormulas() {
    }

    /**
     * Probabilidad de impacto por disparo: puntería (firma contra resolución × nivel de inteligencia) × esquive ×
     * modificador de precisión (órdenes y estrategias), entre 0 y MAX_HIT_CHANCE.
     */
    public static double hitChance(double sizeFactor, double signatureBonus, double intelFactor, double dodgeFactor,
                                   double accuracyModifier) {
        return clamp(sizeFactor * signatureBonus * intelFactor * dodgeFactor * accuracyModifier, 0, MAX_HIT_CHANCE);
    }

    /**
     * Bonificación de la firma: (firma del grupo blanco / firma mínima del arma)^SIGNATURE_BONUS_EXPONENT, entre
     * SIGNATURE_BONUS_MIN y SIGNATURE_BONUS_MAX. Positiva si se le ve más de lo que el arma necesita, negativa si
     * menos. Sin firma mínima, ×1.
     */
    public static double signatureBonus(double groupSignature, double minSignature) {
        if (minSignature <= 0) {
            return 1.0;
        }
        if (groupSignature <= 0) {
            return SIGNATURE_BONUS_MIN;
        }
        return clamp(Math.pow(groupSignature / minSignature, SIGNATURE_BONUS_EXPONENT), SIGNATURE_BONUS_MIN,
                SIGNATURE_BONUS_MAX);
    }

    /** Evasión de un blanco: velocidad actual / 100 × maniobrabilidad. */
    public static double evasion(double currentSpeed, double maneuverability) {
        return Math.max(0, currentSpeed) / 100.0 * Math.max(0, maneuverability);
    }

    /**
     * Parte del daño que la dureza del escudo deja llegar al escudo: penetración / dureza efectiva, como mucho 1. La
     * dureza efectiva es la de la clase por la fracción de escudo que le queda a la nave (un escudo desgastado es más
     * blando). Sin dureza, todo.
     */
    public static double shieldHardnessFactor(double penetration, double hardness, double shieldFraction) {
        double effective = hardness * clamp(shieldFraction, 0, 1);
        if (effective <= 0) {
            return 1.0;
        }
        return clamp(Math.max(0, penetration) / effective, 0, 1);
    }

    /** Resultado de un impacto sobre una nave: lo que quita al escudo, al casco y la parte del casco que llegó con el
     * escudo en pie (penetrated) y lo que paró el blindaje (armor: lo que iba al casco y el blindaje no dejó pasar). */
    public record Impact(double shield, double hull, double penetrated, double armor) {
        public Impact(double shield, double hull, double penetrated) {
            this(shield, hull, penetrated, 0);
        }

        public double total() {
            return shield + hull;
        }
    }

    /**
     * Reparte un impacto sobre una nave con shieldLeft de escudo (de maxShield) y hullLeft de casco. Sin escudo, todo
     * va al casco por el blindaje. Con escudo: SHIELD_AFFECTED_SHARE del impacto va al escudo, reducido por su dureza
     * (shieldHardnessFactor); si el escudo no aguanta, la parte del impacto que no cubre pasa al casco. El resto
     * (SHIELD_BLEED_SHARE) pasa siempre al casco. Lo que llega al casco se multiplica por el blindaje (armorFactor).
     * Nada pasa del escudo y el casco que quedan.
     */
    public static Impact impact(double damage, double penetration, double hardness, double shieldLeft, double maxShield,
                                double armorFactor, double hullLeft) {
        if (damage <= 0) {
            return new Impact(0, 0, 0);
        }
        if (shieldLeft <= 1e-9) {
            return new Impact(0, Math.min(hullLeft, damage * armorFactor), 0, armorStopped(damage, armorFactor));
        }
        double shieldPart = damage * SHIELD_AFFECTED_SHARE;
        double toShield = shieldPart * shieldHardnessFactor(penetration, hardness,
                maxShield > 0 ? shieldLeft / maxShield : 1.0);
        double absorbed = Math.min(shieldLeft, toShield);
        double uncovered = toShield > absorbed ? shieldPart * (1 - absorbed / toShield) : 0;   // lo que el escudo no cubrió
        double bleed = damage * SHIELD_BLEED_SHARE * armorFactor;
        double hull = Math.min(hullLeft, bleed + uncovered * armorFactor);
        return new Impact(absorbed, hull, Math.min(hull, bleed),
                armorStopped(damage * SHIELD_BLEED_SHARE + uncovered, armorFactor));
    }

    /** Lo que para el blindaje de un daño que va al casco: la parte que el factor de blindaje no deja pasar. */
    static double armorStopped(double toHull, double armorFactor) {
        return Math.max(0, toHull * (1 - armorFactor));
    }

    /** Naves de un grupo que hacen fuego focalizado: FOCUS_FRACTION de ellas, redondeando hacia abajo. */
    public static int focusShips(int ships) {
        return focusShips(ships, 1.0);
    }

    /**
     * Naves de un grupo que hacen fuego focalizado con el modificador FOCUS_FIRE: FOCUS_FRACTION × factor de ellas
     * (como mucho todas), redondeando hacia abajo.
     */
    public static int focusShips(int ships, double factor) {
        if (ships <= 0) {
            return 0;
        }
        double fraction = clamp(FOCUS_FRACTION * factor, 0, 1);
        return Math.min(ships, (int) Math.floor(ships * fraction + 1e-9));
    }

    /**
     * Fracción de la defensa contra misiles según la distancia (unidades) desde la que se lanzó el misil: a quemarropa
     * rinde MISSILE_DEFENSE_CLOSE_FACTOR y sube linealmente hasta el máximo (1) a MISSILE_DEFENSE_FULL_DISTANCE.
     */
    public static double missileDefenseFactor(double distanceUnits) {
        double t = clamp(Math.max(0, distanceUnits) / MISSILE_DEFENSE_FULL_DISTANCE, 0, 1);
        return MISSILE_DEFENSE_CLOSE_FACTOR + (1 - MISSILE_DEFENSE_CLOSE_FACTOR) * t;
    }

    /**
     * Velocidad del misil frente a las defensas: MISSILE_REFERENCE_SPEED / velocidad (más rápido, más difícil de
     * derribar), con tope MISSILE_SPEED_MAX_FACTOR. Sin velocidad, 1. Multiplica el antiaéreo y la defensa propia.
     */
    public static double missileSpeedFactor(double missileSpeed) {
        if (missileSpeed <= 0) {
            return 1.0;
        }
        return clamp(MISSILE_REFERENCE_SPEED / missileSpeed, 0, MISSILE_SPEED_MAX_FACTOR);
    }

    /** Probabilidad de que las bengalas desvíen un misil: base × distancia × velocidad, tope 1. */
    public static double missileStopChance(double baseChance, double distanceUnits, double missileSpeed) {
        return clamp(baseChance * missileDefenseFactor(distanceUnits) * missileSpeedFactor(missileSpeed), 0, 1);
    }

    /**
     * Intentos del antiaéreo contra un misil, por su vuelo simulado (el misil se resuelve en el tick en que se lanza):
     * 1 al lanzarse + 1 por cada tick entero de vuelo, ⌊distancia / velocidad⌋ (velocidad en unidades del eje por
     * tick). Sin velocidad, 1.
     */
    public static int interceptAttempts(double distanceUnits, double missileSpeed) {
        if (missileSpeed <= 0) {
            return 1;
        }
        return 1 + (int) Math.floor(Math.max(0, distanceUnits) / missileSpeed + 1e-9);
    }

    /** Probabilidad de derribar un misil con 'attempts' intentos de probabilidad attemptChance: 1 − (1 − p)^n. */
    public static double interceptChance(double attemptChance, int attempts) {
        return 1 - Math.pow(1 - clamp(attemptChance, 0, 1), Math.max(0, attempts));
    }

    /** Probabilidad de que el antiaéreo derribe un misil lanzado desde esa distancia (interceptAttempts). */
    public static double antiAirStopChance(double attemptChance, double distanceUnits, double missileSpeed) {
        return interceptChance(attemptChance, interceptAttempts(distanceUnits, missileSpeed));
    }

    /** Distancia en pasos (DISTANCE_STEP_UNITS) para el esquive: 0 en el mismo punto, 1 a un paso... */
    public static double distanceSteps(double distanceUnits) {
        return Math.max(0, distanceUnits) / DISTANCE_STEP_UNITS;
    }


    /**
     * Tamaño del blanco (firma de serie de su clase, por nave) frente a la resolución del arma:
     * 1 / (1 + SIGNATURE_SCALE × (resolución / tamaño)^k). Vale el 75 % con tamaño = resolución, se acerca a 1 con
     * blancos más grandes y a 0 con los más pequeños: solo resta. Sin resolución, 1.
     */
    public static double sizeFactor(double signature, double resolution) {
        if (resolution <= 0) {
            return 1.0;
        }
        if (signature <= 0) {
            return 0.0;
        }
        return 1.0 / (1.0 + SIGNATURE_SCALE * Math.pow(resolution / signature, SIGNATURE_EXPONENT));
    }

    /**
     * Puntería según la inteligencia, sin saltos: recta de MIN_INTEL_ACCURACY en Posicionando (40) a
     * MAX_INTEL_ACCURACY en Completado (95); por debajo de Posicionando, el mínimo (no se rastrea).
     */
    public static double intelAccuracyFactor(double intel) {
        double from = IntelLevel.POSITIONING.threshold();
        double t = clamp((intel - from) / (IntelLevel.COMPLETE.threshold() - from), 0, 1);
        return MIN_INTEL_ACCURACY + (MAX_INTEL_ACCURACY - MIN_INTEL_ACCURACY) * t;
    }

    /**
     * Esquive: lo que el blanco no consigue apartarse, con su evasión E (velocidad actual / 100 × maniobrabilidad) y la
     * distancia d (pasos: distanceSteps):
     *  - de lejos, el vuelo del proyectil: 1 / (1 + (E × (d + 1) / velocidad del proyectil)²);
     *  - de cerca, el seguimiento de la montura: 1 / (1 + (E / ((d + 1) × seguimiento))²).
     * El producto es máximo a √(velocidad / seguimiento) - 1 pasos (idealDistance), sea cual sea el blanco; lo ágil que
     * puede ser un blanco al que aún acierta lo da velocidad × seguimiento. Sin evasión, 1; sin proyectil o
     * seguimiento contra un blanco que esquiva, 0.
     */
    public static double dodgeFactor(double evasion, double distance, double projectileSpeed, double tracking) {
        if (evasion <= 0) {
            return 1.0;
        }
        if (projectileSpeed <= 0 || tracking <= 0) {
            return 0.0;
        }
        double span = 1 + Math.max(0, distance);
        double flight = evasion * span / projectileSpeed;
        double turn = evasion / (span * tracking);
        return 1.0 / (1.0 + flight * flight) / (1.0 + turn * turn);
    }

    /** Escala de la velocidad: con empuje igual a la firma, la nave va a 100. */
    public static final double SPEED_SCALE = 100.0;

    /**
     * Velocidad que da la propulsión: 100 × √(empuje total / firma), redondeada y como mínimo 1. A más firma, más
     * empuje para la misma velocidad, y apilar propulsores rinde cada vez menos (el doble de velocidad pide 4 veces el
     * empuje).
     */
    public static int speedFromThrust(double thrust, int signature) {
        if (thrust <= 0) {
            return 1;
        }
        return Math.max(1, (int) Math.round(SPEED_SCALE * Math.sqrt(thrust / Math.max(1, signature))));
    }

    /**
     * Distancia (pasos) a la que el blanco esquiva menos: √(velocidad del proyectil / seguimiento) - 1, como mínimo 0.
     * No depende del blanco.
     */
    public static double idealDistance(double projectileSpeed, double tracking) {
        if (projectileSpeed <= 0 || tracking <= 0) {
            return 0.0;
        }
        return Math.max(0, Math.sqrt(projectileSpeed / tracking) - 1);
    }

    /** Cuanto más se sabe del blanco, antes se fija: lineal de ×0,4 con 0 a ×1,25 con Completado (95). */
    public static double intelLockFactor(double intel) {
        double t = intel / IntelLevel.COMPLETE.threshold();
        return MIN_INTEL_LOCK + (MAX_INTEL_LOCK - MIN_INTEL_LOCK) * clamp(t, 0, 1);
    }

    /**
     * Fracción del daño que pasa el blindaje: la parte que no le afecta (1 - ARMOR_AFFECTED_SHARE) entra siempre y la
     * otra se reduce a penetración / blindaje (sin suelo). Penetración ≥ blindaje: todo.
     */
    public static double armorFactor(double penetration, double armor) {
        if (armor <= 0) {
            return 1.0;
        }
        return 1 - ARMOR_AFFECTED_SHARE + ARMOR_AFFECTED_SHARE * clamp(penetration / armor, 0, 1.0);
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /** Naves de referencia del tamaño: con ellas la firma de impacto del grupo es la de una nave. */
    public static int groupReference(ShipSize size) {
        if (size == null) {
            return GROUP_REFERENCE_MEDIUM;
        }
        return switch (size) {
            case SMALL -> GROUP_REFERENCE_SMALL;
            case MEDIUM -> GROUP_REFERENCE_MEDIUM;
            case LARGE -> GROUP_REFERENCE_LARGE;
        };
    }

    /** Multiplicador de la firma de impacto por el número de naves: (n / referencia)^0,5. Cazas: 1 ×0,32, 10 ×1, 40 ×2. */
    public static double impactGroupFactor(ShipSize size, double ships) {
        if (ships <= 0) {
            return 0;
        }
        return Math.pow(ships / groupReference(size), IMPACT_GROUP_EXPONENT);
    }
}
