package com.microgames.fallenempire.factions.rules;

/** Lo que hace una ruta comercial, visto por el jugador ({@link TradeRouteRules}). */
public enum TradeKind {
    BUY("Compra"),
    SELL("Venta");

    private final String label;

    TradeKind(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
