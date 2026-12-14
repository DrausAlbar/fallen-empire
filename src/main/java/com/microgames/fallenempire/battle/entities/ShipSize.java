package com.microgames.fallenempire.battle.entities;

/**
 * Tamaño de una clase de nave. Es lo que se ve de un grupo enemigo con poca información
 * y decide cuánta información se pierde cuando ese grupo retrocede.
 * Para apuntar las armas se usa la firma, no el tamaño.
 */
public enum ShipSize {
    SMALL("pequeño"),
    MEDIUM("mediano"),
    LARGE("grande");

    private final String label;

    ShipSize(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
