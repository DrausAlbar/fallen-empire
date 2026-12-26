package com.microgames.fallenempire.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.game.engine.PulseContext;

/** Previsión de lo que produce y gasta una colonia por pulso: coincide con lo que hace la etapa de producción. */
class ColonyFlowsTest {

    private static final String METAL = "RES063";
    private static final String CARBON = "RES012";
    private static final String STEEL = "RES016";
    private static final String FOOD = "RES027";
    private static final int PULSES = 50;

    private final ColonyFixture f = new ColonyFixture(2);
    private final Colony home = f.homeColony(100);

    @BeforeEach
    void setUp() {
        f.starter.founded(f.game, f.empires.rows().get(0), 0);
    }

    private Map<String, ColonyFlows.Flow> flows() {
        return f.flows.of(home, f.economy.catalog());
    }

    /** Refinería solo con acero (REC001: metal + carbono). */
    private void steelRefinery() {
        ColonyBuilding b = new ColonyBuilding(home, 1, 1, "CON11", 1);
        b.setAllocation("REC001=100");
        f.buildings.repository(ColonyBuildingRepository.class).save(b);
    }

    @Test
    void thePopulationAndTheRecipesSpend() {
        steelRefinery();
        f.put(home, CARBON, 1000);
        ColonyFlows.Flow steel = flows().get(STEEL);
        assertTrue(steel.produced() > 0);
        assertFalse(steel.starved());
        assertEquals(steel.produced(), flows().get(METAL).consumed(), 1e-9, "1 de metal por acero");
        assertEquals(steel.produced(), flows().get(CARBON).consumed(), 1e-9);
        assertEquals(-steel.produced(), flows().get(CARBON).net(), 1e-9);
        assertEquals(home.getPopulation() / 1000 * 0.4, flows().get(FOOD).consumed(), 1e-9);
    }

    @Test
    void withoutIngredientsItCountsOnlyWhatCanBeMade() {
        steelRefinery();
        ColonyFlows.Flow steel = flows().get(STEEL);
        assertEquals(0, steel.produced(), 1e-9);
        assertTrue(steel.starved());
        f.put(home, CARBON, 1);
        assertEquals(1, flows().get(STEEL).produced(), 1e-9);
    }

    @Test
    void theForecastMatchesThePulses() {
        steelRefinery();
        f.put(home, CARBON, 5000);
        f.put(home, METAL, 5000);
        f.put(home, STEEL, 0); // sitio para todo el acero
        Map<String, ColonyFlows.Flow> expected = flows();
        double steel = f.warehouse.amount(home, STEEL);
        double metal = f.warehouse.amount(home, METAL);
        for (int i = 1; i <= PULSES; i++) {
            f.production.run(new PulseContext(f.game, i, i * 600L, new Random(1)));
        }
        assertEquals(expected.get(STEEL).produced() * PULSES, f.warehouse.amount(home, STEEL) - steel, 1.001,
                "como mucho, un lote a medias");
        assertEquals(expected.get(METAL).net() * PULSES, f.warehouse.amount(home, METAL) - metal, 1.001);
    }
}
