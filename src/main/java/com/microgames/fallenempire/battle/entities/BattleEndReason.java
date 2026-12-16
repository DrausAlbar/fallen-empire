package com.microgames.fallenempire.battle.entities;

public enum BattleEndReason {
    GOAL_ACHIEVED,   // se cumplió el objetivo
    MORALE,   // un bando se quedó sin moral
    ANNIHILATION,   // un bando sin naves
    SUPPLIES,   // un bando sin suministros
    TURN_LIMIT  // se llegó al límite de turnos (BattleRules.MAX_TURNS): gana quien conserve más casco, 3 a 2
}
