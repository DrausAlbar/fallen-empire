package com.microgames.fallenempire.battle.combat;

/**
 * Constantes y fórmulas del combate. TODOS los números son PROVISIONALES: se ajustarán con el simulador de equilibrio.
 * Son funciones puras, fáciles de probar y de cambiar sin tocar el motor.
 */
public final class CombatFormulas {

    // La visibilidad (información sobre cada grupo enemigo) está en InfoFormulas.

    // Disparo
    public static final double MAX_HIT_CHANCE = 0.95;
    public static final double MIN_PENETRATION_FACTOR = 0.1;    // el suelo: el blindaje nunca anula el daño del todo
    public static final double DAMAGE_VARIANCE = 0.10;          // ±10 % por andanada

    // Grupos en tránsito: esquivan más (agilidad x2) y se ven menos
    public static final double TRANSIT_AGILITY_MULTIPLIER = 2.0;
    public static final double TRANSIT_SIGNATURE_MULTIPLIER = 0.5;

    // Información sobre el blanco en la fijación: con el suelo se fija al 40 %, con 100 al 125 %
    public static final double MIN_INFO_ACCURACY = 0.4;
    public static final double MAX_INFO_ACCURACY = 1.25;

    // Puntería: contra una firma igual a la resolución del arma acierta el 75 % (1 / (1 + SIGNATURE_SCALE)); la
    // pendiente es SIGNATURE_EXPONENT (con 2, la mitad de firma deja el 43 % y el doble, el 92 %)
    public static final double SIGNATURE_SCALE = 1.0 / 3.0;
    public static final double SIGNATURE_EXPONENT = 2.0;
    // Puntería según el nivel de información (en saltos): posición fijada, identificado, estado e información completa
    public static final double INFO_HIT_POSITION = 0.5;
    public static final double INFO_HIT_IDENTIFIED = 0.8;
    public static final double INFO_HIT_STATUS = 1.0;
    public static final double INFO_HIT_FULL = 1.2;

    // Adquisición: una incursión fija a su objetivo más rápido
    public static final double STRIKE_ACQUISITION_MULTIPLIER = 2.0;

    // Defensa contra misiles: cuanto más lejos se lanza el misil, más fácil es evitarlo. A esta distancia (en zonas)
    // la defensa llega a su máximo; lanzado desde la misma zona rinde solo esta fracción.
    public static final int MISSILE_DEFENSE_FULL_DISTANCE = 2;
    public static final double MISSILE_DEFENSE_CLOSE_FACTOR = 2.0 / 3.0;
    // Probabilidad máxima del antiaéreo de un destructor de derribar un misil (60 % lanzado desde su misma zona)
    public static final double INTERCEPT_MAX_CHANCE = 0.6;
    // Un misil (arma interceptable) que pasa las defensas impacta con esta probabilidad: su riesgo es la intercepción
    public static final double MISSILE_HIT_CHANCE = 1.0;

    // Elección de blanco: el tamaño que prefiere el arma (su prioridad de objetivo) vale más
    public static final double PREFERRED_TARGET_WEIGHT = 1.5;

    // Escudo: fracción máxima del daño que la penetración hace atravesar
    public static final double MAX_SHIELD_BLEED = 0.8;
    // Paso mínimo: aunque la penetración no supere el escudo, siempre pasa una parte pequeña, que crece con la
    // penetración del arma y tiende a MIN_BLEED_MAX (autocañón 1,8 %, cañón pesado 10 %, batería principal 15 %).
    public static final double MIN_BLEED_MAX = 0.2;
    public static final double MIN_BLEED_HALF_PENETRATION = 40.0;

    // Fuego focalizado y disperso: esta fracción de las naves que disparan (redondeando hacia arriba) concentra sus
    // armas en una nave cada vez; el resto dispara cada impacto contra una nave al azar del grupo blanco.
    public static final double FOCUS_FRACTION = 1.0 / 4.0;

    // Recursos del bando
    public static final double MORALE_LOSS_FACTOR = 50.0;       // perder todo el casco en un turno = -50 de moral
    public static final int COMMAND_POINTS_PER_ROUND = 1;

    private CombatFormulas() {
    }

    /**
     * Probabilidad de impacto por disparo: puntería (firma contra resolución × nivel de información) × esquive ×
     * modificador de precisión (órdenes y estrategias), entre 0 y MAX_HIT_CHANCE.
     */
    public static double hitChance(double signatureFactor, double infoFactor, double dodgeFactor, double accuracyModifier) {
        return clamp(signatureFactor * infoFactor * dodgeFactor * accuracyModifier, 0, MAX_HIT_CHANCE);
    }

    /**
     * Fracción del daño que la penetración hace atravesar el escudo (va al casco aunque quede escudo):
     * 1 - dureza efectiva / penetración, con un mínimo que depende solo del arma (minShieldBleed) y un tope de
     * MAX_SHIELD_BLEED. La dureza efectiva es la dureza de la clase por la fracción de escudo que le queda a la nave,
     * así que un escudo desgastado deja pasar más. Con el escudo lleno, un cañón medio (25) hace pasar el 60 % contra
     * un caza ligero (dureza 10); contra un destructor (40) solo pasa su mínimo, 7,7 %.
     */
    public static double shieldBleed(double penetration, double hardness, double shieldFraction) {
        if (shieldFraction <= 0) {
            return 1.0;
        }
        if (penetration <= 0) {
            return 0.0;
        }
        double effective = hardness * Math.min(1.0, shieldFraction);
        return clamp(Math.max(minShieldBleed(penetration), 1 - effective / penetration), 0, MAX_SHIELD_BLEED);
    }

    /** Parte del daño que siempre atraviesa el escudo: MIN_BLEED_MAX * pen / (pen + MIN_BLEED_HALF_PENETRATION). */
    public static double minShieldBleed(double penetration) {
        if (penetration <= 0) {
            return 0.0;
        }
        return MIN_BLEED_MAX * penetration / (penetration + MIN_BLEED_HALF_PENETRATION);
    }

    /** Naves de un grupo que hacen fuego focalizado: FOCUS_FRACTION de ellas, redondeando hacia arriba. */
    public static int focusShips(int ships) {
        return focusShips(ships, 1.0);
    }

    /**
     * Naves de un grupo que hacen fuego focalizado con el modificador FOCUS_FIRE: FOCUS_FRACTION × factor de ellas
     * (como mucho todas), redondeando hacia arriba.
     */
    public static int focusShips(int ships, double factor) {
        if (ships <= 0) {
            return 0;
        }
        double fraction = clamp(FOCUS_FRACTION * factor, 0, 1);
        return Math.min(ships, (int) Math.ceil(ships * fraction - 1e-9));
    }

    /**
     * Fracción de la defensa contra misiles según la distancia (en zonas) desde la que se lanzó el misil: lanzado
     * desde la misma zona rinde MISSILE_DEFENSE_CLOSE_FACTOR y sube linealmente hasta el máximo (1) a
     * MISSILE_DEFENSE_FULL_DISTANCE zonas.
     */
    public static double missileDefenseFactor(int distance) {
        double t = clamp((double) Math.max(0, distance) / MISSILE_DEFENSE_FULL_DISTANCE, 0, 1);
        return MISSILE_DEFENSE_CLOSE_FACTOR + (1 - MISSILE_DEFENSE_CLOSE_FACTOR) * t;
    }


    /**
     * Firma del blanco frente a la resolución del arma: 1 / (1 + SIGNATURE_SCALE × (resolución / firma)^k). Vale el
     * 75 % con firma = resolución, se acerca a 1 con blancos más grandes y a 0 con los más pequeños. Sin resolución, 1.
     */
    public static double signatureFactor(double signature, double resolution) {
        if (resolution <= 0) {
            return 1.0;
        }
        if (signature <= 0) {
            return 0.0;
        }
        return 1.0 / (1.0 + SIGNATURE_SCALE * Math.pow(resolution / signature, SIGNATURE_EXPONENT));
    }

    /**
     * Puntería según el nivel de información, en saltos: solo contacto 0 (no se dispara), posición fijada ×0,5,
     * identificado ×0,8, estado ×1,0 e información completa ×1,2.
     */
    public static double infoLevelFactor(double info) {
        if (info >= InfoFormulas.FULL_INFO) {
            return INFO_HIT_FULL;
        }
        if (info >= InfoFormulas.STATUS_INFO) {
            return INFO_HIT_STATUS;
        }
        if (info >= InfoFormulas.IDENTIFIED_INFO) {
            return INFO_HIT_IDENTIFIED;
        }
        if (info >= InfoFormulas.POSITION_INFO) {
            return INFO_HIT_POSITION;
        }
        return 0.0;
    }

    /**
     * Esquive: lo que el blanco no consigue apartarse. Dos efectos de la distancia d (zonas) contra la agilidad G del
     * blanco (velocidad / 100 × maniobrabilidad):
     *  - de lejos, el tiempo de vuelo: 1 / (1 + (G × (d + 1) / (velocidad del proyectil × seguimiento))²);
     *  - de cerca, el giro de la montura: 1 / (1 + (G / ((d + 1) × giro))²).
     * El producto es máximo a √(velocidad × seguimiento / giro) - 1 zonas (idealDistance): la distancia media es la
     * más peligrosa. Sin agilidad, 1; sin proyectil, seguimiento o giro contra un blanco ágil, 0.
     */
    public static double dodgeFactor(double agility, int distance, double projectileSpeed, double tracking,
                                     double traverse) {
        if (agility <= 0) {
            return 1.0;
        }
        double vt = projectileSpeed * tracking;
        if (vt <= 0 || traverse <= 0) {
            return 0.0;
        }
        double span = 1 + Math.max(0, distance);
        double flight = agility * span / vt;
        double turn = agility / (span * traverse);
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

    /** Distancia (zonas) a la que el arma esquiva menos: √(velocidad × seguimiento / giro) - 1, como mínimo 0. */
    public static double idealDistance(double projectileSpeed, double tracking, double traverse) {
        if (traverse <= 0 || projectileSpeed * tracking <= 0) {
            return 0.0;
        }
        return Math.max(0, Math.sqrt(projectileSpeed * tracking / traverse) - 1);
    }

    /**
     * Cuanto más se sabe del blanco, antes se fija (velocidad de fijación): lineal entre el suelo de información y la
     * información completa (90; 100 no se alcanza nunca).
     */
    public static double infoFactor(double info) {
        double t = (info - InfoFormulas.INFO_FLOOR) / (InfoFormulas.FULL_INFO - InfoFormulas.INFO_FLOOR);
        return MIN_INFO_ACCURACY + (MAX_INFO_ACCURACY - MIN_INFO_ACCURACY) * clamp(t, 0, 1);
    }

    /** Fracción del daño que pasa el blindaje: penetración / blindaje, entre el suelo y 1. */
    public static double armorFactor(double penetration, double armor) {
        if (armor <= 0) {
            return 1.0;
        }
        return clamp(penetration / armor, MIN_PENETRATION_FACTOR, 1.0);
    }

    /** r01 en [0,1) -> factor en [1 - V, 1 + V). Con r01 = 0,5 vale exactamente 1. */
    public static double variance(double r01) {
        return 1.0 - DAMAGE_VARIANCE + 2 * DAMAGE_VARIANCE * r01;
    }

    /**
     * Distancia efectiva de un disparo: |zonas| más la penalización de alcance de las dos zonas (las Reservas suman 1),
     * tanto si el blanco está en una Reserva como si se dispara desde ella. Dentro de la misma zona no hay penalización:
     * es combate a corta distancia.
     */
    public static int effectiveDistance(int shooterZone, int targetZone, int shooterReachPenalty,
                                        int targetReachPenalty) {
        if (shooterZone == targetZone) {
            return 0;
        }
        return Math.abs(shooterZone - targetZone) + shooterReachPenalty + targetReachPenalty;
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
