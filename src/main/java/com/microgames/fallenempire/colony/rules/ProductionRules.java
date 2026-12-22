package com.microgames.fallenempire.colony.rules;

/**
 * Producción en el pulso (docs/plan-colonias.md 4.5, P5c): cada edificio rinde nivel × trabajadores × estabilidad ×
 * energía. La extracción saca de la fuente de su distrito (por la riqueza); los demás edificios reparten su
 * rendimiento entre sus recetas y cada receta avanza su lote en curso: un lote tarda sus pulsos con el edificio a
 * nivel 1 y toda su producción en ella. Un lote terminado espera si faltan ingredientes.
 */
public final class ProductionRules {

    private ProductionRules() {
    }

    /** Rendimiento de un edificio en el pulso. */
    public static double rate(int level, double staffing, double stability, double energyCoverage) {
        return Math.max(0, level) * clamp(staffing) * clamp(stability) * clamp(energyCoverage);
    }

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