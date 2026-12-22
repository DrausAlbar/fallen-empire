package com.microgames.fallenempire.economy.catalog;

/** Unidad en que se cuentan las cantidades y los precios de un recurso. */
public enum ResourceUnit {
    UNIT("unidad"),
    TON("tonelada"),
    POINT("punto");

    private final String label;

    ResourceUnit(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
