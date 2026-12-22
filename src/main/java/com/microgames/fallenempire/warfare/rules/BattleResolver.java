package com.microgames.fallenempire.warfare.rules;

import com.microgames.fallenempire.game.rules.ColonyModule;

/**
 * Forma de resolver los encuentros entre flotas hostiles del mapa (docs/plan-colonias.md 5.3). El método que
 * resuelve una ronda lo añade el paso 7.2, con las fórmulas del combate automático (se consultan antes de
 * escribirlas: es una mecánica de disparo nueva).
 */
public interface BattleResolver extends ColonyModule {
}