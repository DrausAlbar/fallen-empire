package com.microgames.fallenempire.battle.entities;

/**
 * Canal por el que un bando sabe de un grupo enemigo en el último tick (docs/diseno-sensores.md): el que dio el
 * objetivo más alto. Desde Contacto se le dice al jugador qué está delatando a ese grupo.
 */
public enum IntelChannel {

    RADAR("Radar", "su firma: lo ve el radar"),
    ELECTRONIC("Electrónica", "su radar encendido: lo oye el sensor pasivo"),
    THERMAL("Térmica", "sus motores: lo oye el sensor pasivo"),
    ZONE("Zona", "el bulto de su zona: hay algo ahí"),
    FIRE("Disparos", "sus disparos: el sensor pasivo los oyó");

    private final String label;
    private final String description;

    IntelChannel(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String getLabel() {
        return label;
    }

    public String getDescription() {
        return description;
    }
}
