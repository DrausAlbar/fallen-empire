package com.microgames.fallenempire.fleet.rules;

/**
 * Postura de una flota (docs/plan-colonias.md 2.2, P13): cómo combate sin su jugador. Cuándo se retira cada una del
 * combate automático, en warfare/rules/RetreatRules (paso 7.2); si detiene a las flotas hostiles que pasan por su
 * sistema, {@link #intercepts()} (paso 7.3).
 */
public enum FleetStance {

    PRUDENT("Combatir con prudencia", true,
            "Intercepta a las flotas hostiles que pasan; se retira si pierde buena parte de su valor."),
    TO_THE_DEATH("Luchar a muerte", true, "Intercepta a las flotas hostiles que pasan y no se retira nunca."),
    RETREAT("Retirarse en inferioridad", false,
            "Deja pasar a las flotas hostiles; se retira si el enemigo armado es claramente superior."),
    AVOID("Evitar el combate", false,
            "Deja pasar a las flotas hostiles; si está en inferioridad se retira sin disparar.");

    /** La postura de una flota nueva. */
    public static final FleetStance DEFAULT = PRUDENT;

    private final String label;
    private final boolean intercepts;
    private final String description;

    FleetStance(String label, boolean intercepts, String description) {
        this.label = label;
        this.intercepts = intercepts;
        this.description = description;
    }

    public String getLabel() {
        return label;
    }

    /** Si detiene a las flotas hostiles que pasan por su sistema (si está armada). */
    public boolean intercepts() {
        return intercepts;
    }

    public String getDescription() {
        return description;
    }
}
