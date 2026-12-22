package com.microgames.fallenempire.economy.catalog;

/**
 * Qué se puede hacer con un recurso (docs/plan-colonias.md, P5): una mercancía se comercia y se transporta; la energía
 * es de consumo de la colonia (ni se comercia ni se transporta); los recursos de progreso no son mercancías (alimentan
 * los árboles de tecnologías y políticas y la diplomacia).
 */
public enum ResourceScope {
    GOOD("Mercancía", "Se comercia y se transporta."),
    COLONY("De la colonia", "Se produce y se consume en la colonia: ni se comercia ni se transporta."),
    PROGRESS("Progreso", "No es una mercancía: alimenta tecnologías, políticas o diplomacia.");

    private final String label;
    private final String description;

    ResourceScope(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String getLabel() {
        return label;
    }

    public String getDescription() {
        return description;
    }

    /** Solo las mercancías se compran y se venden (y llevan grupo de mercado y volatilidad). */
    public boolean isTradable() {
        return this == GOOD;
    }
}
