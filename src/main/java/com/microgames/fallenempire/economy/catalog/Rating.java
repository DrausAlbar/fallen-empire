package com.microgames.fallenempire.economy.catalog;

/** Escala cualitativa del catálogo: volatilidad sugerida del precio y valor estratégico de un recurso. */
public enum Rating {
    LOW("Baja"),
    MEDIUM("Media"),
    HIGH("Alta"),
    VERY_HIGH("Muy alta"),
    /** Solo para el valor estratégico de los recursos de progreso. */
    SPECIAL("Especial");

    private final String label;

    Rating(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
