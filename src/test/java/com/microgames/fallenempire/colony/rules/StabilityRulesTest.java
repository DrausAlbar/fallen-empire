package com.microgames.fallenempire.colony.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.economy.catalog.NeedTier;

/** Estabilidad, población y escalera de consumo. */
class StabilityRulesTest {

    @Test
    void eachNeedTierAddsToTheTargetAndNothingCountsWithoutBasics() {
        assertEquals(50, StabilityRules.target(1, 0, 0), 1e-9);
        assertEquals(80, StabilityRules.target(1, 1, 0), 1e-9);
        assertEquals(100, StabilityRules.target(1, 1, 1), 1e-9);
        assertEquals(0, StabilityRules.target(0.9, 1, 1), 1e-9);
    }

    @Test
    void itFallsFasterThanItRisesAndStopsAtItsTarget() {
        assertEquals(50.25, StabilityRules.next(50, 1, 1, 0), 1e-9);
        assertEquals(50, StabilityRules.next(49.9, 1, 0, 0), 1e-9);
        assertEquals(79.5, StabilityRules.next(80, 1, 0, 0), 1e-9, "sin confort vuelve hacia 50");
        assertEquals(49.5, StabilityRules.next(50, 0, 0, 0), 1e-9);
        assertEquals(49.95, StabilityRules.next(50, 0.9, 0, 0), 1e-9, "si falta poco, cae despacio");
        assertEquals(0, StabilityRules.next(0.1, 0, 0, 0), 1e-9);
    }

    @Test
    void productionGoesFromHalfToABonus() {
        assertEquals(0.5, StabilityRules.production(0), 1e-9);
        assertEquals(0.8, StabilityRules.production(50), 1e-9);
        assertEquals(1, StabilityRules.production(80), 1e-9);
        assertEquals(1.1, StabilityRules.production(100), 1e-9);
        assertEquals(1.1, ProductionRules.rate(1, 1, StabilityRules.production(100), 1), 1e-9, "la bonificación cuenta");
    }

    @Test
    void comfortSpeedsUpGrowthAndLowStabilityStopsIt() {
        double basic = PopulationRules.next(1000, 5000, 1, 50) - 1000;
        assertEquals(1000 * PopulationRules.GROWTH_PER_PULSE * 0.8, basic, 1e-9);
        assertEquals(basic * 2, PopulationRules.next(1000, 5000, 1, 80) - 1000, 1e-9);
        assertEquals(1000, PopulationRules.next(1000, 5000, 1, 39), 1e-9);
    }

    @Test
    void peopleOnlyLeaveWithoutBasicsAndVeryLowStability() {
        assertEquals(2000, PopulationRules.next(2000, 5000, 0, 20), 1e-9);
        assertEquals(1980, PopulationRules.next(2000, 5000, 0, 0), 1e-9);
        assertEquals(2000, PopulationRules.next(2000, 5000, 1, 0), 1e-9, "con las básicas de vuelta se quedan");
        assertEquals(500, PopulationRules.next(501, 5000, 0, 0), 1e-9);
        assertEquals(500, PopulationRules.next(0, 0, 1, 50), 1e-9, "mínimo de 5 grupos aunque no quepan");
    }

    @Test
    void biggerColoniesUseMorePerPerson() {
        assertEquals(0.5, ConsumptionSteps.factor(999, NeedTier.BASIC), 1e-9);
        assertEquals(0.75, ConsumptionSteps.factor(1000, NeedTier.BASIC), 1e-9);
        assertEquals(1, ConsumptionSteps.factor(1500, NeedTier.BASIC), 1e-9);
        assertEquals(1.25, ConsumptionSteps.factor(2000, NeedTier.BASIC), 1e-9);
        assertEquals(1, PopulationRules.demand(2000, 0.4, NeedTier.BASIC), 1e-9);
        for (NeedTier tier : NeedTier.values()) {
            double last = 0;
            for (int groups = 1; groups <= 50; groups++) {
                double now = PopulationRules.demand(groups * 100, 0.4, tier);
                assertTrue(now > last, "crecer nunca baja el consumo");
                last = now;
            }
        }
    }

    @Test
    void comfortClimbsLaterThanBasicsAndLuxuryLaterStillButSteeper() {
        assertEquals(List.of(10, 15, 20), starts(NeedTier.BASIC));
        assertEquals(List.of(15, 20, 25), starts(NeedTier.COMFORT));
        assertEquals(List.of(20, 30, 40), starts(NeedTier.LUXURY));
        assertEquals(0.5, ConsumptionSteps.factor(1400, NeedTier.COMFORT), 1e-9);
        assertEquals(1, ConsumptionSteps.factor(2000, NeedTier.COMFORT), 1e-9);
        assertEquals(0.5, ConsumptionSteps.factor(1900, NeedTier.LUXURY), 1e-9);
        assertEquals(2, ConsumptionSteps.factor(4000, NeedTier.LUXURY), 1e-9);
    }

    /** Desde cuántos grupos sube cada escalón (sin el primero). */
    private static List<Integer> starts(NeedTier tier) {
        return ConsumptionSteps.of(tier).stream().skip(1).map(ConsumptionSteps.Step::fromGroups).toList();
    }
}
