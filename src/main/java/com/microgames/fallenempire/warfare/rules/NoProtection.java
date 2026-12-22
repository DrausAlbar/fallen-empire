package com.microgames.fallenempire.warfare.rules;

import com.microgames.fallenempire.game.rules.ProtectionMode;

/** Sin protección: cualquier objetivo de asedio se permite. */
public final class NoProtection implements ProtectionPolicy {

    @Override
    public ProtectionMode mode() {
        return ProtectionMode.NONE;
    }

    @Override
    public String description() {
        return "Las colonias se pueden bloquear, saquear y conquistar.";
    }

    @Override
    public String pendingStep() {
        return "7.6";
    }

    @Override
    public boolean allows(SiegeObjective objective) {
        return true;
    }
}