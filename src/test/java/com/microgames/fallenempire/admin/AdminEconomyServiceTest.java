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
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.seed.ResourceCatalogFixture;
import com.microgames.fallenempire.economy.rules.PriceModel;

/** Producción y precios: borrador sembrado, precio de referencia calculado y guardado validado por bloques. */
class AdminEconomyServiceTest {

    private final ResourceCatalogFixture f = ResourceCatalogFixture.seeded();
    private final AdminEconomyService service = new AdminEconomyService(
            f.resources.repository(ResourceRepository.class), f.recipes.repository(RecipeRepository.class),
            f.inputs.repository(RecipeInputRepository.class), f.buildings.repository(ProductionBuildingRepository.class));

    private Resource resource(String code) {
        return f.resources.rows().stream().filter(r -> r.getCode().equals(code)).findFirst().orElseThrow();
    }

    @Test
    void theDraftGivesRawPricesAndNeeds() {
        assertEquals(0.5, resource("RES000").getBasePrice());
        assertEquals(1.0, resource("RES002").getBasePrice());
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

    @Test
    void thePriceAddsValuePerStep() {
        Map<String, Double> prices = PriceModel.prices(Map.of(
                "A", PriceModel.Node.raw(2.0), "B", PriceModel.Node.raw(null),
                "C", new PriceModel.Node(null, true, 2, List.of(new PriceModel.Input("A", 3.0),
                        new PriceModel.Input("B", null))),
                "D", new PriceModel.Node(null, true, 1, List.of(new PriceModel.Input("C", 1.0)))));
        assertEquals(1.0, prices.get("B"));
        assertEquals((3 * 2.0 + 1 * 1.0) / 2 * 1.25, prices.get("C"), 1e-9);
        assertEquals(prices.get("C") * 1.25, prices.get("D"), 1e-9);
    }

    @Test
    void aBadValueSavesNothingInItsBlock() {
        Recipe r = f.recipes.rows().get(0);
        assertEquals(List.of("Pon un número de 1 o más en los pulsos por lote de " + r.getCode() + "."),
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
