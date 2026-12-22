package com.microgames.fallenempire.warfare.rules;

import java.util.List;
import java.util.Random;

import com.microgames.fallenempire.game.rules.ColonyModule;

/**
 * Forma de resolver los encuentros entre flotas hostiles del mapa (docs/plan-colonias.md 5.3): resuelve una ronda de
 * un encuentro sobre los grupos de naves presentes, con el azar del pulso.
 */
public interface BattleResolver extends ColonyModule {

    /** Resuelve una ronda: cambia las naves y el daño de cada grupo. */
    void resolveRound(List<CombatStack> stacks, Random rng, Hostility hostility);
}
