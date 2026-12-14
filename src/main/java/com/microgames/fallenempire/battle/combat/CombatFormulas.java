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

    // Grupos en tránsito: no disparan, esquivan más y se ven menos
    public static final double TRANSIT_EVASION_MULTIPLIER = 2.0;
    public static final double TRANSIT_SIGNATURE_MULTIPLIER = 0.5;

    // Recursos del bando
    public static final double MORALE_LOSS_FACTOR = 50.0;       // perder todo el casco en un turno = -50 de moral
    public static final int COMMAND_POINTS_PER_ROUND = 1;

    private CombatFormulas() {
    }

    /** Probabilidad de impacto por disparo. El seguimiento (tracking) reduce cuánto cuenta la evasión del objetivo. */
    public static double hitChance(double accuracy, double signature, double evasion, double tracking) {
        double dodge = Math.max(0, evasion) * (1 - clamp(tracking, 0, 1));
        double base = (signature + dodge) <= 0 ? accuracy : accuracy * signature / (signature + dodge);
        return clamp(base, MIN_HIT_CHANCE, MAX_HIT_CHANCE);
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
