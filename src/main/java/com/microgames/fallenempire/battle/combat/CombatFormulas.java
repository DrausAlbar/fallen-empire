package com.microgames.fallenempire.battle.combat;

/**
 * Constantes y fórmulas del combate. TODOS los números son PROVISIONALES: se ajustarán con el simulador de equilibrio.
 * Son funciones puras, fáciles de probar y de cambiar sin tocar el motor.
 */
public final class CombatFormulas {

    // Visibilidad: sensores del bando frente a la firma del grupo objetivo
    public static final double IDENTIFY_RATIO = 1.0;   // sensores >= firma * 1,0  -> nivel 2 (identificado)
    public static final double DETECT_RATIO = 0.5;     // sensores >= firma * 0,5  -> nivel 1 (posición)

    // Disparo
    public static final double MIN_HIT_CHANCE = 0.05;
    public static final double MAX_HIT_CHANCE = 0.95;
    public static final double MIN_PENETRATION_FACTOR = 0.1;    // el suelo: el blindaje nunca anula el daño del todo
    public static final double INTELLIGENCE_ACCURACY_BONUS = 0.25;  // con inteligencia al máximo: +25 % de precisión
    public static final double DAMAGE_VARIANCE = 0.10;          // ±10 % por andanada

    // Grupos en tránsito: no disparan, esquivan más y se ven menos
    public static final double TRANSIT_EVASION_MULTIPLIER = 2.0;
    public static final double TRANSIT_SIGNATURE_MULTIPLIER = 0.5;

    // Recursos del bando
    public static final double INTELLIGENCE_DECAY_PER_TURN = 2.0;
    public static final double MORALE_LOSS_FACTOR = 50.0;       // perder todo el casco en un turno = -50 de moral
    public static final int COMMAND_POINTS_PER_ROUND = 1;

    private CombatFormulas() {
    }

    /** 0 oculto, 1 posición conocida, 2 identificado. */
    public static int visibilityLevel(double sensorRating, double signature) {
        if (signature <= 0 || sensorRating >= signature * IDENTIFY_RATIO) {
            return 2;
        }
        if (sensorRating >= signature * DETECT_RATIO) {
            return 1;
        }
        return 0;
    }

    /**
     * Probabilidad de impacto por disparo. El seguimiento (tracking) reduce cuánto cuenta la evasión del objetivo.
     * @param intelligenceRatio inteligencia del bando entre su máximo (0-1)
     */
    public static double hitChance(double accuracy, double signature, double evasion, double tracking,
                                   double intelligenceRatio) {
        double dodge = Math.max(0, evasion) * (1 - clamp(tracking, 0, 1));
        double base = (signature + dodge) <= 0 ? accuracy : accuracy * signature / (signature + dodge);
        double boosted = base * (1 + INTELLIGENCE_ACCURACY_BONUS * clamp(intelligenceRatio, 0, 1));
        return clamp(boosted, MIN_HIT_CHANCE, MAX_HIT_CHANCE);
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

    /** Distancia efectiva de un disparo: |zonas| + penalización de alcance de la zona objetivo (las Reservas suman 1). */
    public static int effectiveDistance(int shooterZone, int targetZone, int targetReachPenalty) {
        return Math.abs(shooterZone - targetZone) + targetReachPenalty;
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
