package com.microgames.fallenempire.battle.combat;

/**
 * Constantes y fórmulas del combate. TODOS los números son PROVISIONALES: se ajustarán con el simulador de equilibrio.
 * Son funciones puras, fáciles de probar y de cambiar sin tocar el motor.
 */
public final class CombatFormulas {

    // La visibilidad (información sobre cada grupo enemigo) está en InfoFormulas.

    // Disparo
    public static final double MIN_HIT_CHANCE = 0.05;
    public static final double MAX_HIT_CHANCE = 0.95;
    public static final double MIN_PENETRATION_FACTOR = 0.1;    // el suelo: el blindaje nunca anula el daño del todo
    public static final double DAMAGE_VARIANCE = 0.10;          // ±10 % por andanada

    // Grupos en tránsito: esquivan más y se ven menos (no disparan salvo en modo Avance)
    public static final double TRANSIT_EVASION_MULTIPLIER = 2.0;
    public static final double TRANSIT_SIGNATURE_MULTIPLIER = 0.5;

    // Información sobre el blanco: con el suelo se apunta (y se fija) al 40 %, con 100 al 125 %
    public static final double MIN_INFO_ACCURACY = 0.4;
    public static final double MAX_INFO_ACCURACY = 1.25;   // con información completa se apunta y se fija mejor que la base

    // Adquisición: una incursión fija a su objetivo más rápido
    public static final double STRIKE_ACQUISITION_MULTIPLIER = 2.0;

    // Defensa contra misiles: cuanto más lejos se lanza el misil, más fácil es evitarlo. A esta distancia (en zonas)
    // la defensa llega a su máximo; lanzado desde la misma zona rinde solo esta fracción.
    public static final int MISSILE_DEFENSE_FULL_DISTANCE = 2;
    public static final double MISSILE_DEFENSE_CLOSE_FACTOR = 2.0 / 3.0;
    // Probabilidad máxima del antiaéreo de un destructor de derribar un misil (60 % lanzado desde su misma zona)
    public static final double INTERCEPT_MAX_CHANCE = 0.9;
    // Un misil (arma interceptable) que pasa las defensas impacta con esta probabilidad: su riesgo es la intercepción
    public static final double MISSILE_HIT_CHANCE = 1.0;

    // Elección de blanco: a un blanco se le asigna en el turno, como mucho, su vida más este margen (por los dados);
    // el daño que pasaría de ahí no cuenta para elegirlo, así el fuego se reparte entre los grupos
    public static final double OVERKILL_MARGIN = 0.3;
    // ... y el tamaño que prefiere el arma (su prioridad de objetivo) vale más
    public static final double PREFERRED_TARGET_WEIGHT = 1.5;

    // Escudo: fracción máxima del daño que la penetración hace atravesar
    public static final double MAX_SHIELD_BLEED = 0.8;
    // Paso mínimo: aunque la penetración no supere el escudo, siempre pasa una parte pequeña, que crece con la
    // penetración del arma y tiende a MIN_BLEED_MAX (autocañón 1,8 %, cañón pesado 10 %, batería principal 15 %).
    public static final double MIN_BLEED_MAX = 0.2;
    public static final double MIN_BLEED_HALF_PENETRATION = 40.0;

    // Fuego focalizado y disperso: esta fracción de las naves que disparan (redondeando hacia arriba) concentra sus
    // armas en una nave cada vez; el resto dispara cada impacto contra una nave al azar del grupo blanco.
    public static final double FOCUS_FRACTION = 1.0 / 3.0;

    // Recursos del bando
    public static final double MORALE_LOSS_FACTOR = 50.0;       // perder todo el casco en un turno = -50 de moral
    public static final int COMMAND_POINTS_PER_ROUND = 1;

    private CombatFormulas() {
    }

    /**
     * Probabilidad de impacto por disparo:
     * precisión x F_alcance (tabla de alcances) x F_tamaño x F_seguimiento x F_info, entre MIN y MAX.
     */
    public static double hitChance(double accuracy, double rangeFactor, double sizeFactor, double trackingFactor,
                                   double infoFactor) {
        return clamp(accuracy * rangeFactor * sizeFactor * trackingFactor * infoFactor,
                MIN_HIT_CHANCE, MAX_HIT_CHANCE);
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
        if (ships <= 0) {
            return 0;
        }
        return Math.min(ships, (int) Math.ceil(ships * FOCUS_FRACTION - 1e-9));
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


    /** Firma del blanco frente a la resolución del arma: las armas grandes apuntan mal a blancos pequeños. */
    public static double sizeFactor(double signature, double resolution) {
        if (resolution <= 0) {
            return 1.0;
        }
        return clamp(Math.max(0, signature) / resolution, 0, 1);
    }

    /**
     * Movimiento aparente del blanco: su evasión, mayor cuanto más cerca (x2 en la misma zona, x1 a 1 zona, x0,5 a 3).
     * El arma lo sigue según su velocidad de seguimiento: T / (T + movimiento).
     */
    public static double trackingFactor(double trackingSpeed, double evasion, int distance) {
        double angular = Math.max(0, evasion) * 2.0 / (1 + Math.max(0, distance));
        if (angular <= 0) {
            return 1.0;
        }
        if (trackingSpeed <= 0) {
            return 0.0;
        }
        return trackingSpeed / (trackingSpeed + angular);
    }

    /** Cuanto más se sabe del blanco, mejor se apunta: lineal entre el suelo de información y 100. */
    public static double infoFactor(double info) {
        double t = (info - InfoFormulas.INFO_FLOOR) / (InfoFormulas.INFO_MAX - InfoFormulas.INFO_FLOOR);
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
