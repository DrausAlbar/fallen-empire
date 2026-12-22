package com.microgames.fallenempire.game.rules;

/** Protección de las colonias en una partida de colonias (docs/plan-colonias.md 6.11 y 7.6). */
public enum ProtectionMode {
    /** Sin protección: las colonias se pueden saquear y conquistar. */
    NONE("Sin protección"),
    /** Primer modo: las colonias no se pierden (se pueden bloquear, no saquear ni conquistar). */
    IMPERIAL("Protección imperial: las colonias no se pierden");

    private final String label;

    ProtectionMode(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}