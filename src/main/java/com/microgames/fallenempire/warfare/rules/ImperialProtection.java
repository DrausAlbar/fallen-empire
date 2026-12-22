package com.microgames.fallenempire.warfare.rules;

import com.microgames.fallenempire.game.rules.ProtectionMode;

/**
 * Protección imperial, la del primer modo: las colonias no se pierden. Se puede combatir en su sistema y
 * bloquearlas, pero no saquearlas ni conquistarlas.
 */
public final class ImperialProtection implements ProtectionPolicy {

    @Override
    public ProtectionMode mode() {
        return ProtectionMode.IMPERIAL;
    }

    @Override
    public String description() {
        return "Las flotas y defensas combaten con normalidad y se puede bloquear una colonia, pero no saquearla ni "
                + "conquistarla.";
    }

    @Override
    public String pendingStep() {
        return "7.6";
    }

    @Override
    public boolean allows(SiegeObjective objective) {
        SiegeEffects e = objective.effects();
        return !e.stealsGoods() && !e.takesColony();
    }
}