package com.microgames.fallenempire.fleet.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Borrador del coste de una nave: proporcional al valor, con mínimos, y mercancías militares o civiles. */
class ShipCostDraftTest {

    @Test
    void theSharesAddUpToOne() {
        assertEquals(1.0, ShipCostDraft.MILITARY.values().stream().mapToDouble(Double::doubleValue).sum(), 1e-9);
        assertEquals(1.0, ShipCostDraft.CIVIL.values().stream().mapToDouble(Double::doubleValue).sum(), 1e-9);
    }

    @Test
    void aCruiserCostsInProportionToItsValue() {
        ShipCostDraft.Draft d = ShipCostDraft.of(2300, false);
        assertEquals(ShipCostDraft.MILITARY.keySet(), d.inputs().keySet());
        assertEquals(29, d.inputs().get("RES031"), "2300 × 0,05 × 0,25");
        assertEquals(18400, d.buildSeconds());
        assertEquals(11500, d.credits());
        assertEquals(4.6, d.upkeep(), 1e-9);
    }

    @Test
    void smallShipsHaveFloors() {
        ShipCostDraft.Draft d = ShipCostDraft.of(10, true);
        assertEquals(ShipCostDraft.CIVIL.keySet(), d.inputs().keySet());
        assertTrue(d.inputs().values().stream().allMatch(n -> n >= 1));
        assertEquals(ShipCostDraft.MIN_BUILD_SECONDS, d.buildSeconds());
    }
}