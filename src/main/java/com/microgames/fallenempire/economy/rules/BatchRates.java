package com.microgames.fallenempire.economy.rules;

import com.microgames.fallenempire.economy.catalog.ResourceTier;

/**
 * Ritmo de las recetas (docs/catalogo-edificios.md 1.5): lotes que hace un edificio por nivel y pulso con toda su
 * producción en una receta de un pulso por lote, según el nivel del producto. Así una mina (10 por pulso) alimenta un par
 * de refinerías, y lo avanzado sale más despacio. Pura.
 */
public final class BatchRates {

    /** Materias primas y refinados. */
    public static final double BASIC = 5;
    /** Componentes. */
    public static final double COMPONENT = 3;
    /** Manufacturados. */
    public static final double FINAL = 1;

    private BatchRates() {
    }

    public static double lotsPerPulse(ResourceTier tier) {
        return switch (tier) {
            case T0, T1, T2 -> BASIC;
            case T3 -> COMPONENT;
            case T4, SPECIAL -> FINAL;
        };
    }
}
