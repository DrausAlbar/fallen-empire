package com.microgames.fallenempire.battle.entities;

public enum ModifierSource {
    ORDER,
    STRATEGY,
    /** Táctica activa del grupo: no se guarda, se añade en memoria al resolver (BattleTacticService.withTactics). */
    TACTIC
}
