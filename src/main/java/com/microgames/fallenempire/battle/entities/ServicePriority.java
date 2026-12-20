package com.microgames.fallenempire.battle.entities;

/** Qué hacen primero las bahías de servicio de un grupo en cada tick (lo elige su táctica): reparar o reabastecer. */
public enum ServicePriority {
    REPAIR("Reparaciones"),
    RESUPPLY("Munición");

    private final String label;

    ServicePriority(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
