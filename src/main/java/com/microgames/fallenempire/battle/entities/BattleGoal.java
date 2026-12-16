package com.microgames.fallenempire.battle.entities;

/** Nivel 1 de la batalla: la meta general. Se ampliará (asedio, bombardeo, ataque a flota...). */
public enum BattleGoal {
    // batalla estelar sin defensas específicas (única meta por ahora)
    OPEN_BATTLE("Batalla espacial", "Destruir la flota enemiga o quebrar su moral");

    private final String label;
    private final String objective;

    BattleGoal(String label, String objective) {
        this.label = label;
        this.objective = objective;
    }

    /** Tipo de batalla, como se muestra en la cabecera. */
    public String getLabel() { return label; }

    /** Objetivo de la batalla (cómo se gana), debajo del tipo. */
    public String getObjective() { return objective; }
}
