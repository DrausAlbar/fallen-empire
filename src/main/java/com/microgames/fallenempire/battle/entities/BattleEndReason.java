package com.microgames.fallenempire.battle.entities;

public enum BattleEndReason {
    GOAL_ACHIEVED,   // se cumplió el objetivo
    MORALE,   // sin uso: la moral aún no está implementada (se conserva por las batallas antiguas)
    ANNIHILATION,   // un bando sin naves
    SUPPLIES,   // un bando sin suministros
    TURN_LIMIT  // se llegó al límite de rondas (BattleRules.MAX_ROUNDS): gana quien conserve más casco, 3 a 2
}
