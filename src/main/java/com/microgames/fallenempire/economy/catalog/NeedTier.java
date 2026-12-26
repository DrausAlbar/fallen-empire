package com.microgames.fallenempire.economy.catalog;

/**
 * Nivel de necesidad de la población que cubre un recurso (docs/plan-colonias.md, P5f): sin las básicas la
 * estabilidad cae y la población acaba marchándose; el confort la sube, y con ella el rendimiento y el crecimiento; el
 * lujo la lleva a la zona de bonificación y sube los impuestos.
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