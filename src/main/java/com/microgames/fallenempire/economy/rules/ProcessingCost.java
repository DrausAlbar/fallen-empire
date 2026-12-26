package com.microgames.fallenempire.economy.rules;

import com.microgames.fallenempire.economy.catalog.ResourceTier;

/**
 * Lo que se suma a los ingredientes en el precio de un producto: el gasto de fabricarlo ({@link #perLot}: energía y mano
 * de obra del edificio mientras hace un lote) y el aumento de valor de su nivel ({@link #valueAdded}). Un edificio hace
 * menos lotes por pulso cuanto más avanzado es el producto ({@link BatchRates}), así que su lote carga más gasto. Pura.
 */
public final class ProcessingCost {

    /** Espacios de trabajo y energía por nivel de un edificio de industria corriente (los del borrador de construcciones). */
    public static final double SPACES_PER_LEVEL = 2;
    public static final double ENERGY_PER_LEVEL = 4;
    /** Créditos que vale el trabajo de un grupo durante un pulso. */
    public static final double WAGE_PER_GROUP = 5;

    /** Aumento de valor de cada nivel de producto, sobre los ingredientes y el gasto. */
    public static final double REFINED_VALUE = 0.10;
    public static final double COMPONENT_VALUE = 0.15;
    public static final double FINAL_VALUE = 0.20;

    private ProcessingCost() {
    }

    /** Energía y mano de obra de un lote, con la energía a ese precio. */
    public static double perLot(ResourceTier tier, int pulsesPerBatch, double energyPrice) {
        return perPulse(energyPrice) * Math.max(1, pulsesPerBatch) / BatchRates.lotsPerPulse(tier);
    }

    /** Lo que gasta un nivel de edificio en un pulso. */
    private static double perPulse(double energyPrice) {
        return SPACES_PER_LEVEL * WAGE_PER_GROUP + ENERGY_PER_LEVEL * energyPrice;
    }

    public static double valueAdded(ResourceTier tier) {
        return switch (tier) {
            case T0, T1, T2 -> REFINED_VALUE;
            case T3 -> COMPONENT_VALUE;
            case T4, SPECIAL -> FINAL_VALUE;
        };
    }
}
