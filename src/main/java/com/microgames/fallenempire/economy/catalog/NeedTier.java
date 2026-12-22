package com.microgames.fallenempire.economy.catalog;

/**
 * Nivel de necesidad de la población que cubre un recurso (docs/plan-colonias.md, P5f): sin las básicas la población
 * no crece y luego baja; el confort da estabilidad y rendimiento; el lujo, impuestos y poder político.
 */
public enum NeedTier {

    BASIC("Básica"),
    COMFORT("Confort"),
    LUXURY("Lujo");

    private final String label;

    NeedTier(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}