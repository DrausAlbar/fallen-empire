package com.microgames.fallenempire.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeOutputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.seed.ResourceCatalogFixture;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.fleet.ShipCosts;
import com.microgames.fallenempire.fleet.catalog.ShipCost;
import com.microgames.fallenempire.fleet.catalog.ShipCostRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Coste de naves: borrador para las clases sin coste, guardado validado y vuelta al borrador. */
class AdminShipCostServiceTest {

    private final ResourceCatalogFixture f = ResourceCatalogFixture.seeded();
    private final MemoryTable<ShipClass> classes = new MemoryTable<>("fe_ship_class", 1);
    private final MemoryTable<ShipCost> costs = new MemoryTable<>("fe_ship_cost", 1);
    private final ShipCosts shipCosts = new ShipCosts(costs.repository(ShipCostRepository.class),
            classes.repository(FleetShipClassRepository.class));
    private final AdminShipCostService service;

    AdminShipCostServiceTest() {
        shipClass("CRUISER", 2300, 0);
        shipClass("HAULER", 400, 500);
        AdminEconomyService economy = new AdminEconomyService(f.resources.repository(ResourceRepository.class),
                f.recipes.repository(RecipeRepository.class), f.inputs.repository(RecipeInputRepository.class),
                f.buildings.repository(ProductionBuildingRepository.class), f.outputs.repository(RecipeOutputRepository.class));
        service = new AdminShipCostService(classes.repository(FleetShipClassRepository.class),
                costs.repository(ShipCostRepository.class), shipCosts, f.resources.repository(ResourceRepository.class),
                economy);
    }

    private void shipClass(String code, double value, int cargo) {
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", (long) classes.rows().size() + 1);
        c.setCode(code);
        c.setName(code);
        c.setValue(value);
        c.setCargoCapacity(cargo);
        classes.repository(FleetShipClassRepository.class).save(c);
    }

    @Test
    void classesWithoutCostShowTheirDraftAndEnsureSavesIt() {
        var rows = service.page().rows();
        assertEquals(2, rows.size());
        assertFalse(rows.get(0).stored());
        assertTrue(rows.get(1).civil(), "la de carga es civil");
        assertTrue(rows.get(1).inputs().stream().anyMatch(i -> i.code().equals("RES032")), "piezas mecánicas");
        assertTrue(Double.parseDouble(rows.get(0).goodsPrice()) > 0);
        assertEquals(2, shipCosts.ensureAll());
        assertEquals(0, shipCosts.ensureAll(), "lo guardado no se repite");
        assertTrue(service.page().rows().get(0).stored());
    }

    @Test
    void savingValidatesAndStores() {
        Map<String, String> form = new HashMap<>(Map.of("buildSeconds", "7200", "credits", "300", "upkeep", "0,5",
                "in_0", "RES031", "qty_0", "10", "in_1", "RES054", "qty_1", "4"));
        assertEquals(List.of(), service.save("CRUISER", form));
        ShipCost saved = costs.rows().get(0);
        assertEquals(7200, saved.getBuildSeconds());
        assertEquals(0.5, saved.getUpkeep());
        assertEquals(Map.of("RES031", 10, "RES054", 4), ShipCosts.inputs(saved.getInputs()));

        form.put("in_2", "RES031");
        form.put("qty_2", "3");
        form.put("buildSeconds", "5");
        List<String> errors = service.save("CRUISER", form);
        assertEquals(2, errors.size(), errors.toString());
        assertEquals(7200, costs.rows().get(0).getBuildSeconds(), "con errores no se guarda nada");
        assertEquals(1, service.save("NOPE", form).size());
    }

    @Test
    void savedCreditsOfTheOldDraftGoUpAndEditedOnesStay() {
        shipCosts.ensureAll();
        ShipCost cruiser = costs.rows().get(0);
        ShipCost hauler = costs.rows().get(1);
        cruiser.setCredits(1150);
        cruiser.setUpkeep(0.46);
        hauler.setCredits(777);   // editado en la herramienta
        assertEquals(1, shipCosts.ensureCreditScale());
        assertEquals(0, shipCosts.ensureCreditScale());
        assertEquals(11500, cruiser.getCredits());
        assertEquals(4.6, cruiser.getUpkeep(), 1e-9);
        assertEquals(777, hauler.getCredits());
    }

    @Test
    void resetGoesBackToTheDraft() {
        service.save("CRUISER", Map.of("buildSeconds", "7200", "credits", "1", "upkeep", "0"));
        assertEquals(List.of(), service.resetToDraft("CRUISER"));
        assertEquals(11500, costs.rows().get(0).getCredits());
    }
}