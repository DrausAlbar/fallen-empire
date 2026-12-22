package com.microgames.fallenempire.economy.catalog;

/**
 * Nivel de un recurso en el catálogo (T0 infraestructura … T4 manufacturado, y los especiales de progreso). Es una
 * etiqueta de diseño: la profundidad real de su cadena la calcula {@link ResourceGraph#depth}.
 */
public enum ResourceTier {
    T0("T0"),
    T1("T1"),
    T2("T2"),
    T3("T3"),
    T4("T4"),
    SPECIAL("Especial");

    private final String label;

    ResourceTier(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
