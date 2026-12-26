package com.microgames.fallenempire.fleet.catalog.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.admin.AdminShipCostService;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.economy.catalog.seed.ResourceCatalogFixture;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.fleet.ShipCosts;
import com.microgames.fallenempire.fleet.catalog.ShipCost;
import com.microgames.fallenempire.fleet.catalog.ShipCostRepository;
import com.microgames.fallenempire.fleet.rules.ShipRecipes;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Carguero ligero: su receta propia, el paso de lo ya guardado y que es lo único que ofrecen los astilleros. */
class LightHaulerRedesignTest {

    private static final String OLD_INPUTS = "RES031=9;RES032=6;RES033=4;RES056=3";

    private final MemoryTable<ShipClass> classTable = new MemoryTable<>("fe_ship_class", 1);
    private final MemoryTable<ShipCost> costTable = new MemoryTable<>("fe_ship_cost", 1);
    private final FleetShipClassRepository classes = classTable.repository(FleetShipClassRepository.class);
    private final ShipCostRepository costs = costTable.repository(ShipCostRepository.class);

    private ShipClass hauler() {
        CargoClassBaseline.ensure(classes);
        return classes.findByCode(ShipRecipes.LIGHT_HAULER).orElseThrow();
    }

    @Test
    void itsRecipeUsesGoodsOfTheCatalogAndFitsInTheTool() {
        ResourceRepository resources = ResourceCatalogFixture.seeded().resources.repository(ResourceRepository.class);
        var recipe = ShipRecipes.of(ShipRecipes.LIGHT_HAULER).orElseThrow();
        assertEquals(12, recipe.inputs().size());
        assertEquals(77, recipe.inputs().values().stream().mapToInt(Integer::intValue).sum());
        recipe.inputs().keySet().forEach(code -> {
            assertNotNull(resources.findByCode(code).orElse(null), code);
            assertEquals(ResourceScope.GOOD, resources.findByCode(code).orElseThrow().getScope(), code);
        });
        assertTrue(recipe.inputs().size() <= AdminShipCostService.INPUT_ROWS);
        assertTrue(ShipCosts.format(recipe.inputs()).length() <= ShipCost.MAX_INPUTS);
        assertEquals(recipe, ShipCosts.draft(hauler()));
    }

    @Test
    void theSavedOneOfBeforeGetsTheNewHoldAndRecipe() {
        ShipClass c = hauler();
        assertEquals(LightHaulerRedesign.CARGO, c.getCargoCapacity());
        c.setCargoCapacity(LightHaulerRedesign.OLD_CARGO);
        costs.save(new ShipCost(ShipRecipes.LIGHT_HAULER, 3600, 2247, 0.9, OLD_INPUTS));
        LightHaulerRedesign.ensure(classes, costs);
        ShipCost saved = costTable.rows().get(0);
        assertEquals(100, c.getCargoCapacity());
        assertEquals(3000, saved.getCredits());
        assertEquals(ShipCosts.draft(c).inputs(), ShipCosts.inputs(saved.getInputs()));
    }

    @Test
    void whatTheStaffEditedStays() {
        ShipClass c = hauler();
        c.setCargoCapacity(250);
        costs.save(new ShipCost(ShipRecipes.LIGHT_HAULER, 3600, 1, 0.9, "RES031=1"));
        LightHaulerRedesign.ensure(classes, costs);
        assertEquals(250, c.getCargoCapacity());
        assertEquals(1, costTable.rows().get(0).getCredits());
        assertEquals("RES031=1", costTable.rows().get(0).getInputs());
    }

    @Test
    void theShipyardsOnlyOfferItForNow() {
        hauler();
        assertEquals(java.util.List.of(ShipRecipes.LIGHT_HAULER), classTable.rows().stream().filter(ShipCosts::offered)
                .map(ShipClass::getCode).toList());
        assertTrue(classTable.rows().stream().allMatch(ShipCosts::buildable), "las demás siguen siendo de astillero");
    }
}
