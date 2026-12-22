package com.microgames.fallenempire.map.catalog;

/** Forma con la que el generador reparte los sectores en el plano. */
public enum GalaxyShape {

    SPIRAL("Espiral"),
    ELLIPTICAL("Elíptica"),
    RING("Anillo"),
    CLUSTERS("Cúmulos");

    private final String label;

    GalaxyShape(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
