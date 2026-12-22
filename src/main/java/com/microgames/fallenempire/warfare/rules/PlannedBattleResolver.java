package com.microgames.fallenempire.warfare.rules;

/** Forma de resolver combates descrita por sus datos, hasta que su paso le dé su propia clase. */
record PlannedBattleResolver(String code, String name, String description, String pendingStep)
        implements BattleResolver {
}