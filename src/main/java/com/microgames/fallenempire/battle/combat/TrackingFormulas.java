package com.microgames.fallenempire.battle.combat;

/**
 * Rastreo y fijación de blancos (computadora de tiro del grupo). Funciones puras; constantes PROVISIONALES.
 *
 * Dos capas:
 *  1. Pool de pistas del GRUPO (TrackingChannel PRINCIPAL, PRIORITY y OPPORTUNITY): cada pista tiene su barra (0-1),
 *     que gana la computadora de tiro de la clase (ShipClass.trackAcquisition). Las armas no ganan rastreo: usan
 *     las pistas del grupo. Cada arma dispara a una pista cuya barra llega a su umbral (Weapon.lockThreshold).
 *  2. Fijación propia del ARMA (TrackingChannel WEAPON; misiles y torpedos, Weapon.lockTicks > 0): se llena a partir
 *     de la pista de su blanco (mejor pista, más rápido) y se gasta al disparar: cada lanzamiento hay que volver a
 *     fijar. Corre a la vez que la cadencia: dispara cuando están listas las dos.
 *
 * Cada pieza es una función propia para poder cambiarla sin tocar las demás; CombatEngine solo las junta.
 */
public final class TrackingFormulas {

    // ---------- Pool de pistas ----------
    /** Barra de pista por tick = adquisición × esta escala × facilidad de fijación × inteligencia: unos 8 ticks con la de línea. */
    public static final double TRACK_RATE_SCALE = 0.35;
    /**
     * Bonificación de oportunidad por defecto (la de cada computadora es Equipment.opportunityBonus → ShipClass): la
     * pista de oportunidad se llena más deprisa, está para aprovechar los momentos.
     */
    public static final double DEFAULT_OPPORTUNITY_BONUS = 1.5;
    /**
     * Bonificación de rastreo sobre el objetivo de una misión (BattleStack.missionTargetId): las misiones que van a por
     * un blanco concreto lo rastrean más deprisa.
     */
    public static final double MISSION_TARGET_RATE_BONUS = 2.0;
    /**
     * Retención por defecto (la de cada computadora es Equipment.retention → ShipClass): parte de la barra que conserva
     * por tick una pista cuyo blanco deja de poder seguirse.
     */
    public static final double DEFAULT_RETENTION = 0.75;
    /** Por debajo de esta barra, una pista que no se puede seguir se suelta. */
    public static final double TRACK_DROP_BELOW = 0.05;
    /** Inteligencia mínima para rastrear un blanco (Posicionando): las armas piden además la suya para disparar. */
    public static final double TRACK_MIN_INTEL = IntelLevel.POSITIONING.threshold();
    /** La prioritaria pasa a principal solo si su blanco vale al menos esto más (y su pista ya está tan llena). */
    public static final double PRINCIPAL_SWITCH_MARGIN = 1.5;
    /** La prioritaria y la de oportunidad cambian de blanco solo si el nuevo vale al menos esto más (pierden la barra). */
    public static final double CHANNEL_SWITCH_MARGIN = 1.25;
    /** Un arma dispara a la pista principal salvo que otro blanco listo espere al menos esto más de daño. */
    public static final double FIRE_SWITCH_MARGIN = 1.5;
    /** Blancos de prioridad (ShipClass.targetPriority, naves de apoyo y capital): solo cuenta si se conoce su clase. */
    public static final double PRIORITY_MIN_INTEL = IntelLevel.SCANNING.threshold();
    /** Por debajo de esta probabilidad de impacto un blanco casi no cuenta para elegir (LOW_HIT_FOCUS_WEIGHT). */
    public static final double MIN_FOCUS_HIT_CHANCE = 0.15;
    public static final double LOW_HIT_FOCUS_WEIGHT = 0.1;
    /** Número máximo de pistas: principal, prioritaria y oportunidad (con menos, las primeras). */
    public static final int MAX_TRACKS = 3;

    // ---------- Fijación propia del arma ----------
    /** Un arma con fijación propia cambia de blanco solo si el nuevo vale al menos esto más (pierde su fijación). */
    public static final double WEAPON_SWITCH_MARGIN = 1.5;

    private TrackingFormulas() {
    }

    /**
     * Peso de la prioridad de la clase del blanco (ShipClass.targetPriority; sin valor, 1): solo si se sabe qué
     * clase es (inteligencia ≥ PRIORITY_MIN_INTEL, Escaneando). Antes, todos valen igual.
     */
    public static double classPriority(double targetPriority, double intel) {
        if (intel < PRIORITY_MIN_INTEL || targetPriority <= 0) {
            return 1.0;
        }
        return targetPriority;
    }

    /** Un blanco al que casi no se acierta (menos de MIN_FOCUS_HIT_CHANCE) no debe ser el foco: su valor baja. */
    public static double focusWeight(double hitChance) {
        return hitChance < MIN_FOCUS_HIT_CHANCE ? LOW_HIT_FOCUS_WEIGHT : 1.0;
    }

    /** Lo que sube la barra de una pista en un tick. */
    public static double trackRate(double acquisition, double trackability, double intel, boolean opportunity,
                                   double opportunityBonus, boolean missionTarget) {
        double rate = Math.max(0, acquisition) * TRACK_RATE_SCALE * Math.max(0, trackability)
                * CombatFormulas.intelLockFactor(intel);
        if (opportunity) {
            rate *= Math.max(0, opportunityBonus);
        }
        if (missionTarget) {
            rate *= MISSION_TARGET_RATE_BONUS;
        }
        return rate;
    }

    /** Se puede rastrear y disparar con esta inteligencia: la que pide el pool y la que pide el arma. */
    public static boolean intelEnough(double intel, double weaponMinIntel) {
        return intel >= Math.max(TRACK_MIN_INTEL, weaponMinIntel) - 1e-9;
    }

    /** Ticks que tarda una pista llena perdida en soltarse con esta retención (-1: nunca). */
    public static int ticksToDrop(double retention) {
        if (retention >= 1) {
            return -1;
        }
        if (retention <= 0) {
            return 1;
        }
        return (int) Math.ceil(Math.log(TRACK_DROP_BELOW) / Math.log(retention) - 1e-9);
    }

    /** Barra tras un tick en que su blanco no se puede seguir: conserva la retención de la computadora (0-1). */
    public static double decayed(double progress, double retention) {
        return progress * Math.max(0, Math.min(1, retention));
    }

    /** La pista que no se puede seguir se suelta cuando su barra queda por debajo de TRACK_DROP_BELOW. */
    public static boolean lost(double progress) {
        return progress < TRACK_DROP_BELOW;
    }

    /** Barra tras crecer, sin pasar de 1. */
    public static double grown(double progress, double rate) {
        return Math.min(1.0, Math.max(0, progress) + Math.max(0, rate));
    }

    /** Umbral efectivo del arma sobre la pista: entre casi 0 y 1. */
    public static double threshold(double lockThreshold) {
        return Math.max(1e-6, Math.min(1.0, lockThreshold));
    }

    /** La pista está lista para el arma. */
    public static boolean ready(double trackProgress, double lockThreshold) {
        return trackProgress >= threshold(lockThreshold) - 1e-9;
    }

    /** Compensa cambiar: el nuevo vale al menos margin veces lo actual. */
    public static boolean worthSwitching(double currentValue, double newValue, double margin) {
        return newValue >= currentValue * margin - 1e-12 && newValue > currentValue + 1e-12;
    }

    /** Valor de un blanco para la pista de oportunidad: lo que vale × lo rápido que se rastrea, mejor cerca. */
    public static double opportunityScore(double value, double rate, double distance) {
        return Math.max(0, value) * Math.max(0, rate) / (1.0 + Math.max(0, distance));
    }

    /** Lo que sube en un tick la fijación propia del arma: la pista de su blanco / sus ticks de fijación. */
    public static double weaponLockRate(double trackProgress, double lockTicks) {
        if (lockTicks <= 0) {
            return 1.0;
        }
        return Math.max(0, trackProgress) / lockTicks;
    }

    /** El arma necesita fijación propia (misiles y torpedos). */
    public static boolean needsWeaponLock(double lockTicks) {
        return lockTicks > 0;
    }

    /** Ticks que faltan para llegar a 'goal' a ese ritmo; -1 si no sube. */
    public static int ticksTo(double progress, double goal, double rate) {
        if (progress >= goal - 1e-9) {
            return 0;
        }
        if (rate <= 1e-9) {
            return -1;
        }
        return (int) Math.ceil((goal - progress) / rate - 1e-9);
    }
}
