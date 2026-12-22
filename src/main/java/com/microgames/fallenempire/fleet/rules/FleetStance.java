package com.microgames.fallenempire.fleet.rules;

/**
 * Postura de una flota (docs/plan-colonias.md 2.2, P13): cómo combate sin su jugador. Las reglas de cada una llegan con
 * el combate automático (pasos 7.2 y 7.3); por ahora solo se elige y se guarda.
 */
public enum FleetStance {

    PRUDENT("Combatir con prudencia"),
    TO_THE_DEATH("Luchar a muerte"),
    RETREAT("Retirarse en inferioridad"),
    AVOID("Evitar el combate");

    /** La postura de una flota nueva. */
    public static final FleetStance DEFAULT = PRUDENT;

    private final String label;

    FleetStance(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}