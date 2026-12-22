package com.microgames.fallenempire.warfare.rules;

import java.util.List;
import java.util.Random;

/** Forma de resolver combates descrita por sus datos, hasta que su paso le dé su propia clase. */
record PlannedBattleResolver(String code, String name, String description, String pendingStep)
        implements BattleResolver {

    @Override
    public void resolveRound(List<CombatStack> stacks, Random rng, Hostility hostility) {
        throw new UnsupportedOperationException(name + ": llega con el paso " + pendingStep);
    }
}
