package com.microgames.fallenempire.game.engine;

/**
 * Etapas del pulso estratégico, en su orden fijo (docs/plan-colonias.md 5.2), como las del turno de batalla. Cada
 * etapa la aportan una o más mecánicas ({@link PulseStep}). No reordenarlas: comparten el azar del pulso.
 */
public enum PulseStage {
    PRODUCTION("Producción"),
    POPULATION("Consumo y población"),
    LOGISTICS("Logística"),
    COMBAT("Encuentros y combate"),
    MARKETS("Mercados"),
    FACTIONS("Facciones y piratas"),
    VISION("Visión"),
    CONTROL("Control y puntos"),
    VICTORY("Victoria");

    private final String label;

    PulseStage(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}