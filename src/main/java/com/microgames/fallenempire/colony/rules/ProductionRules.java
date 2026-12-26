package com.microgames.fallenempire.colony.rules;

/**
 * Producción en el pulso (docs/plan-colonias.md 4.5, P5c): cada edificio rinde nivel × espacios de trabajo cubiertos × estabilidad ×
 * energía × lo que sumen o resten las zonas de su distrito (ZoneModifiers). La extracción saca de la fuente de su distrito (por la riqueza); en los demás, cada
 * grupo de trabajadores está en una receta (RecipeCrews) y cada receta avanza sus lotes: por nivel y pulso, los de su producto
 * (economy.rules.BatchRates) entre los pulsos por lote de la receta, y más si el edificio está especializado en ella. Un lote terminado espera si faltan ingredientes.
 */
public final class ProductionRules {

    private ProductionRules() {
    }

    /** Rendimiento de un edificio en el pulso; {@code stability}: el que da la estabilidad ({@link StabilityRules#production}),
     * que puede pasar de 1. */
    public static double rate(int level, double staffing, double stability, double energyCoverage) {
        return Math.max(0, level) * clamp(staffing) * Math.max(0, stability) * clamp(energyCoverage);
    }

    /** Por cuánto se multiplica el rendimiento con ese % de más del gobierno de su distrito. */
    public static double districtFactor(int bonusPercent) {
        return 1 + Math.max(0, bonusPercent) / 100.0;
    }

    /** Rendimiento de lo que se saca del entorno, sin yacimiento: el de uno normal (%). */
    public static final int AMBIENT_YIELD_PERCENT = 100;

    /** Lo que saca un edificio de extracción en el pulso. */
    public static double extraction(double perPulse, int yieldPercent, double rate) {
        return Math.max(0, perPulse) * Math.max(0, yieldPercent) / 100.0 * rate;
    }

    /** Avance del lote de una receta tras el pulso. */
    public static double advance(double progress, double rate, double fraction, int pulsesPerBatch) {
        return progress + rate * clamp(fraction) / Math.max(1, pulsesPerBatch);
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }
}