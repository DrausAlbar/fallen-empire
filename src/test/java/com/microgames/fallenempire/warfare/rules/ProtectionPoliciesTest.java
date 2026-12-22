package com.microgames.fallenempire.warfare.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.game.rules.ProtectionMode;

class ProtectionPoliciesTest {

    private static SiegeObjective objective(String code) {
        return SiegeObjectives.REGISTRY.find(code).orElseThrow();
    }

    @Test
    void everyProtectionModeHasItsPolicy() {
        for (ProtectionMode mode : ProtectionMode.values()) {
            assertEquals(mode, ProtectionPolicies.forMode(mode).mode());
        }
        assertEquals(ProtectionMode.values().length, ProtectionPolicies.REGISTRY.all().size());
    }

    @Test
    void imperialProtectionAllowsOnlyTheBlockade() {
        ProtectionPolicy imperial = ProtectionPolicies.forMode(ProtectionMode.IMPERIAL);
        assertTrue(imperial.allows(objective(SiegeObjectives.BLOCKADE)));
        assertFalse(imperial.allows(objective(SiegeObjectives.RAID)));
        assertFalse(imperial.allows(objective(SiegeObjectives.CONQUEST)));
    }

    @Test
    void imperialProtectionDecidesByEffectsSoANewObjectiveIsCovered() {
        SiegeObjective plunderAndTake = new PlannedSiegeObjective("X", "X", "-",
                new SiegeEffects(false, false, true), null);
        assertFalse(ProtectionPolicies.forMode(ProtectionMode.IMPERIAL).allows(plunderAndTake));
    }

    @Test
    void withoutProtectionEverythingIsAllowed() {
        ProtectionPolicy none = ProtectionPolicies.forMode(ProtectionMode.NONE);
        for (SiegeObjective o : SiegeObjectives.REGISTRY.all()) {
            assertTrue(none.allows(o), o.code());
        }
    }
}