package com.microgames.fallenempire.warfare.rules;

/**
 * Fórmulas del combate automático del modo colonias (docs/plan-colonias.md 7.2). Siguen las del combate táctico
 * (battle/combat/CombatFormulas, que el modo colonias no puede usar: ArchitectureTest) pero sin zonas ni distancias:
 * cada arma dispara a su distancia ideal, con la inteligencia de referencia de las tablas de equilibrio. TODOS los
 * números son PROVISIONALES: se calibran en la herramienta (Flotas → Combate automático) contra el duelo táctico.
 * Puras, sin azar.
 */
public final class AutoCombatFormulas {

    /** Ticks tácticos de fuego que vale una ronda automática (una ronda por pulso). */
    public static final int ROUND_TICKS = 12;
    /** Pasos en que se divide la ronda: entre paso y paso se cuentan las bajas y el fuego baja con ellas. */
    public static final int ROUND_STEPS = 4;
    /** Tope de rondas de la simulación de la herramienta. */
    public static final int MAX_SIMULATED_ROUNDS = 200;

    /** Puntería por la inteligencia: la de referencia de las tablas de equilibrio (×1). */
    public static final double INTEL_ACCURACY = 1.0;
    public static final double MAX_HIT_CHANCE = 0.95;
    /** Contra una nave de firma igual a la resolución del arma acierta el 75 % (1 / (1 + escala)). */
    public static final double SIGNATURE_SCALE = 1.0 / 3.0;
    public static final double SIGNATURE_EXPONENT = 2.0;
    /** Firma del grupo contra la firma mínima del arma: (firma / mínima)^exponente, entre mínimo y máximo. */
    public static final double SIGNATURE_BONUS_EXPONENT = 0.5;
    public static final double SIGNATURE_BONUS_MIN = 0.5;
    public static final double SIGNATURE_BONUS_MAX = 1.5;
    /** Firma del grupo: la de una nave × (naves / referencia del tamaño)^exponente. */
    public static final double GROUP_EXPONENT = 0.5;
    public static final int GROUP_REFERENCE_SMALL = 10;
    public static final int GROUP_REFERENCE_MEDIUM = 5;
    public static final int GROUP_REFERENCE_LARGE = 2;
    /** Misiles: llegan a su blanco con esta probabilidad (resume bengalas y antiaéreos). */
    public static final double MISSILE_HIT_CHANCE = 0.7;
    /** Un arma reparte más fuego hacia las clases de su tamaño preferido. */
    public static final double PREFERRED_TARGET_WEIGHT = 1.5;
    /** Parte del daño que va al escudo mientras aguanta; el resto pasa siempre al casco. */
    public static final double SHIELD_AFFECTED_SHARE = 0.8;
    /** Parte del daño al casco que reduce el blindaje; el resto entra siempre. */
    public static final double ARMOR_AFFECTED_SHARE = 0.8;
    /** Suerte de cada grupo en cada paso: su fuego se multiplica por un valor entre 1 - LUCK y 1 + LUCK. */
    public static final double LUCK_SPREAD = 0.15;
    /** Un grupo que se retira antes de la ronda no dispara y recibe esta parte del fuego que le toca. */
    public static final double RETREAT_EXPOSURE = 0.5;

    private static final double EPS = 1e-9;
    private static final double CADENCE_SCALE = 100.0;

    private AutoCombatFormulas() {
    }

    /** Ticks de fuego de cada paso de la ronda. */
    public static double stepTicks() {
        return ROUND_TICKS / (double) ROUND_STEPS;
    }

    /**
     * Disparos sostenidos por tick de una montura, con su cargador y su recarga, como en el combate táctico: con
     * cadencia menor que 1 dispara varias veces por tick; si no, una cada ⌈cadencia⌉ ticks; al vaciar el cargador,
     * {@code cooldown} ticks sin disparar.
     */
    public static double sustainedShotsPerTick(double cadence, int magazine, int cooldown) {
        double c = Math.max(0, Math.round(cadence * CADENCE_SCALE) / CADENCE_SCALE);
        int mag = Math.max(1, magazine);
        int cool = Math.max(0, cooldown);
        if (c > EPS && c < 1) {
            int perTick = Math.max(1, (int) Math.floor(1 / c + EPS));
            return mag / (double) ((mag + perTick - 1) / perTick + cool);
        }
        int interval = Math.max(1, (int) Math.ceil(c - EPS));
        return mag / (double) ((mag - 1) * interval + cool + 1);
    }

    /** Naves de referencia del tamaño (SMALL, MEDIUM, LARGE): con ellas la firma del grupo es la de una nave. */
    public static int groupReference(String size) {
        if ("SMALL".equals(size)) {
            return GROUP_REFERENCE_SMALL;
        }
        if ("LARGE".equals(size)) {
            return GROUP_REFERENCE_LARGE;
        }
        return GROUP_REFERENCE_MEDIUM;
    }

    /** Firma de un grupo de naves para el impacto. */
    public static double groupSignature(double signature, int ships, String size) {
        if (ships <= 0) {
            return 0;
        }
        return signature * Math.pow(ships / (double) groupReference(size), GROUP_EXPONENT);
    }

    /** Tamaño del blanco contra la resolución del arma: 1 / (1 + escala × (resolución / firma)^k); sin resolución, 1. */
    public static double sizeFactor(double signature, double resolution) {
        if (resolution <= 0) {
            return 1.0;
        }
        if (signature <= 0) {
            return 0.0;
        }
        return 1.0 / (1.0 + SIGNATURE_SCALE * Math.pow(resolution / signature, SIGNATURE_EXPONENT));
    }

    /** Firma del grupo contra la firma mínima del arma; sin firma mínima, ×1. */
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

    /** Evasión del blanco: velocidad / 100 × maniobrabilidad. */
    public static double evasion(double speed, double maneuverability) {
        return Math.max(0, speed) / 100.0 * Math.max(0, maneuverability);
    }

    /**
     * Lo que el blanco no consigue esquivar, a la distancia ideal del arma (√(proyectil / seguimiento) - 1 pasos): el
     * vuelo del proyectil y el giro de la montura, como en el combate táctico. Sin evasión, 1; sin proyectil o
     * seguimiento contra un blanco que esquiva, 0.
     */
    public static double dodgeFactor(double evasion, double projectileSpeed, double tracking) {
        if (evasion <= 0) {
            return 1.0;
        }
        if (projectileSpeed <= 0 || tracking <= 0) {
            return 0.0;
        }
        double span = Math.max(1, Math.sqrt(projectileSpeed / tracking));
        double flight = evasion * span / projectileSpeed;
        double turn = evasion / (span * tracking);
        return 1.0 / (1.0 + flight * flight) / (1.0 + turn * turn);
    }

    /** Probabilidad de impacto de un arma contra un grupo (los misiles, MISSILE_HIT_CHANCE). */
    public static double hitChance(CombatGun gun, CombatShip target, int targetShips) {
        if (gun.missile()) {
            return MISSILE_HIT_CHANCE;
        }
        double size = sizeFactor(target.signature(), gun.resolution());
        double bonus = signatureBonus(groupSignature(target.signature(), targetShips, target.size()), gun.minSignature());
        double dodge = dodgeFactor(target.evasion(), gun.projectileSpeed(), gun.tracking());
        return clamp(size * bonus * dodge * INTEL_ACCURACY, 0, MAX_HIT_CHANCE);
    }

    /** Peso de un grupo como blanco de un arma: firma × naves, más si es del tamaño preferido del arma. */
    public static double targetWeight(CombatGun gun, CombatShip target, int targetShips) {
        double w = Math.max(1, target.signature()) * Math.max(0, targetShips);
        return gun.preferredSize() != null && gun.preferredSize().equals(target.size()) ? w * PREFERRED_TARGET_WEIGHT
                : w;
    }

    /** Parte del daño que deja pasar el blindaje (penetración ≥ blindaje: todo). */
    public static double armorFactor(double penetration, double armor) {
        if (armor <= 0) {
            return 1.0;
        }
        return 1 - ARMOR_AFFECTED_SHARE + ARMOR_AFFECTED_SHARE * clamp(penetration / armor, 0, 1);
    }

    /** Parte del daño que la dureza del escudo deja llegar al escudo (un escudo gastado es más blando). */
    public static double shieldHardnessFactor(double penetration, double hardness, double shieldFraction) {
        double effective = hardness * clamp(shieldFraction, 0, 1);
        if (effective <= 0) {
            return 1.0;
        }
        return clamp(Math.max(0, penetration) / effective, 0, 1);
    }

    /** Lo que un daño quita al escudo y al casco de un grupo. */
    public record Hit(double shield, double hull) {
    }

    /**
     * Reparte el daño de un paso sobre un grupo con {@code shieldLeft} de escudo (de {@code maxShield}), como un
     * impacto del combate táctico: SHIELD_AFFECTED_SHARE va al escudo reducido por su dureza; lo que el escudo no cubre
     * y el resto van al casco, reducidos por el blindaje.
     */
    public static Hit hit(double damage, double penetration, double hardness, double armor, double shieldLeft,
                          double maxShield) {
        if (damage <= 0) {
            return new Hit(0, 0);
        }
        double armorPass = armorFactor(penetration, armor);
        if (shieldLeft <= EPS) {
            return new Hit(0, damage * armorPass);
        }
        double shieldPart = damage * SHIELD_AFFECTED_SHARE;
        double toShield = shieldPart * shieldHardnessFactor(penetration, hardness,
                maxShield > 0 ? shieldLeft / maxShield : 1.0);
        double absorbed = Math.min(shieldLeft, toShield);
        double uncovered = toShield > absorbed ? shieldPart * (1 - absorbed / toShield) : 0;
        return new Hit(absorbed, (damage * (1 - SHIELD_AFFECTED_SHARE) + uncovered) * armorPass);
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
