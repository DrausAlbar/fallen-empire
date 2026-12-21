package com.microgames.fallenempire.battle.entities;

/**
 * Tipo de emisión de un arma al disparar (docs/diseno-sensores.md): la oye el sensor pasivo enemigo por ese canal.
 * Térmica: cañones, torpedos (el calor del disparo o del motor). Electrónica: radar de tiro y guiado de misiles.
 */
public enum EmissionType {

    THERMAL("Térmica"),
    ELECTRONIC("Electrónica");

    private final String label;

    EmissionType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** El tipo o, si falta, térmica. */
    public static EmissionType orDefault(EmissionType type) {
        return type == null ? THERMAL : type;
    }
}
