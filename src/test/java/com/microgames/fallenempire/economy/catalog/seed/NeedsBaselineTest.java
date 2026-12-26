package com.microgames.fallenempire.economy.catalog.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.economy.catalog.NeedTier;
import com.microgames.fallenempire.economy.catalog.Resource;

/** El consumo de la población del catálogo ya guardado: solo cambia si sigue siendo el de un borrador anterior. */
class NeedsBaselineTest {

    private static Resource goods(NeedTier tier, double per1000) {
        Resource r = new Resource("RES045");
        r.setNeedTier(tier);
        r.setNeedPer1000(per1000);
        return r;
    }

    @Test
    void theOldDraftsMoveToTheCheaperOneOnlyOnce() {
        for (double old : new double[] {1.0, 0.2}) {
            Resource r = goods(NeedTier.COMFORT, old);
            assertTrue(NeedsBaseline.apply(r));
            assertEquals(0.05, r.getNeedPer1000(), 1e-9);
            assertFalse(NeedsBaseline.apply(r));
        }
    }

    @Test
    void whatTheStaffChangedStays() {
        Resource r = goods(NeedTier.COMFORT, 0.12);
        assertFalse(NeedsBaseline.apply(r));
        assertEquals(0.12, r.getNeedPer1000(), 1e-9);
        assertFalse(NeedsBaseline.apply(goods(NeedTier.LUXURY, 0.2)), "otro nivel: también es del personal");
    }
}
