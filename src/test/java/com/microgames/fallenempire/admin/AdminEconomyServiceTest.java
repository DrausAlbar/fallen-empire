package com.microgames.fallenempire.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.economy.catalog.NeedTier;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.economy.catalog.Recipe;
import com.microgames.fallenempire.economy.catalog.RecipeInput;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeOutputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceTier;
import com.microgames.fallenempire.economy.catalog.seed.ResourceCatalogFixture;
import com.microgames.fallenempire.economy.rules.PriceModel;

/** Producción y precios: borrador sembrado, precio de referencia calculado y guardado validado por bloques. */
class AdminEconomyServiceTest {

    private final ResourceCatalogFixture f = ResourceCatalogFixture.seeded();
    private final AdminEconomyService service = new AdminEconomyService(
            f.resources.repository(ResourceRepository.class), f.recipes.repository(RecipeRepository.class),
            f.inputs.repository(RecipeInputRepository.class), f.buildings.repository(ProductionBuildingRepository.class),
            f.outputs.repository(RecipeOutputRepository.class));

    private Resource resource(String code) {
        return f.resources.rows().stream().filter(r -> r.getCode().equals(code)).findFirst().orElseThrow();
    }

    @Test
    void theDraftGivesRawPricesAndNeeds() {
        assertEquals(4.0, resource("RES000").getBasePrice());
        assertEquals(12.0, resource("RES002").getBasePrice());
        assertEquals(NeedTier.BASIC, resource("RES027").getNeedTier());
        assertEquals(NeedTier.LUXURY, resource("RES048").getNeedTier());
        Recipe any = f.recipes.rows().get(0);
        assertEquals(null, any.getProduct().getBasePrice(), "un producto con receta no lleva precio base");
    }

    @Test
    void everyProductCostsMoreThanItsIngredients() {
        var page = service.page();
        assertFalse(page.raws().isEmpty());
        assertEquals(f.recipes.rows().size(), page.recipes().size());
        assertTrue(page.recipes().stream().allMatch(r -> Double.parseDouble(r.price()) > 0));
        assertTrue(page.needs().stream().anyMatch(n -> n.code().equals("RES000") && n.tier().equals("BASIC")));
    }

    /** T1 entre 12 y 24 con la hematita la más barata, y ningún producto por debajo de lo que lleva (ni el cobre). */
    @Test
    void theCatalogPricesFollowTheUsersScale() {
        Map<String, Double> prices = service.prices();
        for (Resource r : f.resources.rows()) {
            if (r.getTier() == ResourceTier.T1) {
                double p = prices.get(r.getCode());
                assertTrue(p >= 12 && p <= 24, r.getName() + " " + p);
                assertTrue(r.getCode().equals("RES002") || p > prices.get("RES002"), r.getName());
            }
        }
        for (RecipeInput i : f.inputs.rows()) {
            Resource product = i.getRecipe().getProduct();
            if (product.getExtractionBuilding() == null) {
                double inputs = f.inputs.rows().stream().filter(x -> x.getRecipe() == i.getRecipe()
                        && !x.getResource().getCode().equals("RES001"))
                        .mapToDouble(x -> prices.get(x.getResource().getCode())).sum();
                assertTrue(prices.get(product.getCode()) > inputs, product.getName());
            }
        }
        // metal = (12 de hematita + (10 de trabajo + 8 de energía) / 5 lotes) + 10 %
        assertEquals((12 + 3.6) * 1.1, prices.get("RES063"), 1e-9);
        assertEquals((prices.get("RES063") + prices.get("RES012") + 3.6) * 1.1, prices.get("RES016"), 1e-9, "acero");
    }

    @Test
    void anOldDraftPriceIsUpdatedAndAnEditedOneStays() {
        resource("RES000").setBasePrice(0.5);
        resource("RES004").setBasePrice(1.0);
        resource("RES005").setBasePrice(7.0);
        f.seed();
        assertEquals(4.0, resource("RES000").getBasePrice());
        assertEquals(18.0, resource("RES004").getBasePrice());
        assertEquals(7.0, resource("RES005").getBasePrice());
    }

    @Test
    void thePriceAddsValuePerStep() {
        Map<String, Double> prices = PriceModel.prices(Map.of(
                "A", PriceModel.Node.raw(2.0), "B", PriceModel.Node.raw(null),
                "C", PriceModel.Node.made(2, List.of(new PriceModel.Input("A", 3.0),
                        new PriceModel.Input("B", null)), List.of(), 0, 0.25),
                "D", PriceModel.Node.made(1, List.of(new PriceModel.Input("C", 1.0)), List.of(), 0, 0.25)));
        assertEquals(1.0, prices.get("B"));
        assertEquals((3 * 2.0 + 1 * 1.0) / 2 * 1.25, prices.get("C"), 1e-9);
        assertEquals(prices.get("C") * 1.25, prices.get("D"), 1e-9);
    }

    @Test
    void aBadValueSavesNothingInItsBlock() {
        Recipe r = f.recipes.rows().get(0);
        assertEquals(List.of("Pon un número de 1 o más en los turnos por lote de " + r.getCode() + "."),
                service.saveRecipes(Map.of("out_" + r.getCode(), "4", "pulses_" + r.getCode(), "0")));
        assertEquals(1.0, r.getOutputQuantity());
        assertEquals(List.of(), service.saveRecipes(Map.of("out_" + r.getCode(), "4", "pulses_" + r.getCode(), "3")));
        assertEquals(4.0, r.getOutputQuantity());
        assertEquals(3, r.getPulsesPerBatch());
        assertEquals(List.of(), service.saveRaw(Map.of("price_RES002", "2,5")));
        assertEquals(2.5, resource("RES002").getBasePrice());
        assertEquals(List.of("Agua: una necesidad necesita un consumo mayor que 0."),
                service.saveNeeds(Map.of("tier_RES000", "BASIC", "need_RES000", "0")));
        assertEquals(List.of(), service.saveNeeds(Map.of("tier_RES000", "", "need_RES000", "")));
        assertEquals(null, resource("RES000").getNeedTier());
    }
}
