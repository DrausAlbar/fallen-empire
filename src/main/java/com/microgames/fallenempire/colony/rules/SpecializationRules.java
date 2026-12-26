package com.microgames.fallenempire.colony.rules;

import com.microgames.fallenempire.colony.catalog.ConstructionType;

/**
 * Especialización (docs/catalogo-edificios.md 1.4): desde el nivel {@link #MIN_LEVEL}, un edificio que puede fabricar
 * varias recetas elige una y avanza sus lotes más deprisa (gasta ingredientes en la misma proporción, no más energía ni
 * trabajadores). Las demás se fabrican como siempre. La primera elección es gratis; cambiarla cuesta los créditos de la
 * mejora a ese nivel. Pura.
 */
public final class SpecializationRules {

    public static final int MIN_LEVEL = 3;
    /** Bonificación en el nivel mínimo y lo que suma cada nivel más, hasta {@link #MAX_BONUS}. */
    public static final double BASE_BONUS = 0.30;
    public static final double BONUS_PER_LEVEL = 0.10;
    public static final double MAX_BONUS = 0.50;

    private SpecializationRules() {
    }

    /** Si ese tipo de edificio se puede especializar (a partir del nivel mínimo). */
    public static boolean available(ConstructionType t, int recipes) {
        return !t.isExtraction() && recipes > 1 && t.getMaxLevel() >= MIN_LEVEL;
    }

    /** Bonificación de la receta elegida (0,3 = +30 %) en ese nivel. */
    public static double bonus(int level) {
        return level < MIN_LEVEL ? 0 : Math.min(MAX_BONUS, BASE_BONUS + (level - MIN_LEVEL) * BONUS_PER_LEVEL);
    }

    /** Por cuánto se multiplica el avance de una receta con esa especialización (vacía = ninguna). */
    public static double factor(String specialization, String recipe, int level) {
        return recipe.equals(specialization) ? 1 + bonus(level) : 1;
    }

    /** Créditos de elegir receta: la primera vez, nada. */
    public static long cost(ConstructionType t, String current) {
        return current == null || current.isEmpty() ? 0 : BuildCosts.credits(t, MIN_LEVEL);
    }
}
