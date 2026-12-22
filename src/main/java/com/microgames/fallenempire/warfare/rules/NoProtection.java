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
        return "Las colonias se pueden bloquear, saquear y conquistar. Sin paz al empezar ni protección de novato.";
    }

    @Override
    public boolean shields() {
        return false;
    }

    @Override
    public boolean allows(SiegeObjective objective) {
        return true;
    }
}