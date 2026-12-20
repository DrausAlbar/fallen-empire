package com.microgames.fallenempire.battle.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Reglas de la computadora de tiro, cada una por separado. */
class TrackingFormulasTest {

    @Test
    void theTrackRateScalesTheAcquisitionAndTheOpportunityTrackIsFaster() {
        double full = CombatFormulas.intelLockFactor(IntelFormulas.INTEL_MAX);
        assertEquals(0.4 * TrackingFormulas.TRACK_RATE_SCALE * full,
                TrackingFormulas.trackRate(0.4, 1, IntelFormulas.INTEL_MAX, false, 1.5, false), 1e-9);
        assertEquals(1.75 * TrackingFormulas.trackRate(0.4, 1, 60, false, 1.75, false),
                TrackingFormulas.trackRate(0.4, 1, 60, true, 1.75, false), 1e-9);
    }

    @Test
    void aBarDecaysGraduallyAndIsLostWhenAlmostEmpty() {
        assertEquals(0.6, TrackingFormulas.decayed(1.0, 0.6), 1e-9);   // cada computadora con su retención
        assertFalse(TrackingFormulas.lost(0.06));
        assertTrue(TrackingFormulas.lost(TrackingFormulas.decayed(0.06, 0.75)));
        assertEquals(6, TrackingFormulas.ticksToDrop(0.6));
        assertEquals(19, TrackingFormulas.ticksToDrop(0.85));
        assertEquals(-1, TrackingFormulas.ticksToDrop(1));
        assertEquals(1.0, TrackingFormulas.grown(0.9, 0.3), 1e-9);   // nunca pasa de 1
    }

    @Test
    void thresholdsAboveOneCountAsOneAndTrackingNeedsPositioning() {
        assertEquals(1.0, TrackingFormulas.threshold(2.0), 1e-9);
        assertTrue(TrackingFormulas.ready(1.0, 2.0));
        assertFalse(TrackingFormulas.intelEnough(39, 20));   // el pool pide Posicionando aunque el arma pida menos
        assertTrue(TrackingFormulas.intelEnough(40, 20));
        assertFalse(TrackingFormulas.intelEnough(70, 80));   // y el arma, lo suyo
    }

    @Test
    void aWeaponLockFillsInItsTicksWithAFullTrackAndSlowerWithAWeakOne() {
        assertEquals(1.0 / 3, TrackingFormulas.weaponLockRate(1.0, 3), 1e-9);
        assertEquals(0.5 / 3, TrackingFormulas.weaponLockRate(0.5, 3), 1e-9);
        assertFalse(TrackingFormulas.needsWeaponLock(0));
        assertEquals(3, TrackingFormulas.ticksTo(0, 1, TrackingFormulas.weaponLockRate(1.0, 3)));
        assertEquals(-1, TrackingFormulas.ticksTo(0.2, 1, 0));
    }

    @Test
    void onlyAClearlyBetterTargetIsWorthSwitching() {
        assertFalse(TrackingFormulas.worthSwitching(10, 12, TrackingFormulas.CHANNEL_SWITCH_MARGIN));
        assertTrue(TrackingFormulas.worthSwitching(10, 12.5, TrackingFormulas.CHANNEL_SWITCH_MARGIN));
        assertTrue(TrackingFormulas.opportunityScore(10, 0.2, 0) > TrackingFormulas.opportunityScore(10, 0.2, 2));
    }
}
