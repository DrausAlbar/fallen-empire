package com.microgames.fallenempire.factions.rules;

/** Comportamiento descrito por sus datos, hasta que su paso le dé su propia clase. */
record PlannedFactionBehavior(String code, String name, String description, String pendingStep)
        implements FactionBehavior {
}