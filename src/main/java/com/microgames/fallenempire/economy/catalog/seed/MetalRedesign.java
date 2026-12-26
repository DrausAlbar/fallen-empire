package com.microgames.fallenempire.economy.catalog.seed;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.economy.catalog.MarketGroupRepository;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.economy.catalog.Rating;
import com.microgames.fallenempire.economy.catalog.Recipe;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeOutput;
import com.microgames.fallenempire.economy.catalog.RecipeOutputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceGroup;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.economy.catalog.ResourceTier;
import com.microgames.fallenempire.economy.catalog.ResourceUnit;

/**
 * El metal (25-12-2026, decisión del usuario), entre la hematita y el acero:
 * <ul>
 * <li>Hematita + energía → metal (T2), en la refinería metalúrgica.</li>
 * <li>El acero gasta metal en lugar de hematita (y carbono y energía, como antes).</li>
 * <li>El cobre ya no da ácidos químicos.</li>
 * </ul>
 * Nació como "Metal ferroso" y materia prima T1; el mismo día pasó a llamarse Metal y a ser un material refinado T2
 * ({@link #ensureNameAndTier}). Una sola vez, al crear el recurso: lo que cambie después el personal se respeta. De las recetas solo cambia lo que
 * sigue como en el borrador.
 */
final class MetalRedesign {

    static final String METAL = "RES063";
    static final String METAL_NAME = "Metal";
    /** Nombre con el que se creó el recurso. */
    static final String OLD_NAME = "Metal ferroso";

    private static final String ENERGY = "RES001";
    private static final String HEMATITE = "RES002";
    private static final String ACIDS = "RES019";
    private static final String REFINERY = "BLD007";
    private static final String PROCESSED_METALS = "GM06";

    private static final String STEEL_RECIPE = "REC001";
    private static final String COPPER_RECIPE = "REC003";
    /** Ácidos por lote que daba el cobre en el borrador. */
    private static final double OLD_COPPER_ACIDS = 0.3;

    private final ResourceRepository resources;
    private final RecipeRepository recipes;
    private final RecipeOutputRepository outputs;

    private MetalRedesign(ResourceRepository resources, RecipeRepository recipes,
                                 RecipeOutputRepository outputs) {
        this.resources = resources;
        this.recipes = recipes;
        this.outputs = outputs;
    }

    static void ensure(ProductionBuildingRepository buildings, MarketGroupRepository groups,
                       ResourceRepository resources, RecipeRepository recipes, RecipeInputRepository inputs,
                       RecipeOutputRepository outputs) {
        if (resources.findByCode(METAL).isPresent()) {
            ensureNameAndTier(resources);
            return;
        }
        resources.save(metal(groups));
        ResourceCatalogBaseline.addRecipe(metalRecipe(), buildings, resources, recipes, inputs, outputs);
        MetalRedesign step = new MetalRedesign(resources, recipes, outputs);
        IngredientSwap.apply(step.recipe(STEEL_RECIPE), HEMATITE, METAL, resources, inputs);
        step.removeCoproduct(COPPER_RECIPE, ACIDS, OLD_COPPER_ACIDS);
    }

    /** Pasa el metal al nombre y al nivel nuevos, solo si aún se llama como al crearse. */
    private static void ensureNameAndTier(ResourceRepository resources) {
        resources.findByCode(METAL).filter(r -> OLD_NAME.equals(r.getName())).ifPresent(r -> {
            r.setName(METAL_NAME);
            if (r.getTier() == ResourceTier.T1) {
                r.setTier(ResourceTier.T2);
            }
            resources.save(r);
        });
    }

    private static Resource metal(MarketGroupRepository groups) {
        Resource r = new Resource(METAL);
        r.setName(METAL_NAME);
        r.setTier(ResourceTier.T2);
        r.setGroup(ResourceGroup.REFINED);
        r.setSubcategory("Metal");
        r.setUnit(ResourceUnit.TON);
        r.setScope(ResourceScope.GOOD);
        r.setMarketGroup(groups.findAll().stream().filter(g -> g.getCode().equals(PROCESSED_METALS)).findFirst()
                .orElse(null));
        r.setVolatility(Rating.MEDIUM);
        r.setStrategicValue(Rating.MEDIUM);
        r.setNotes("Material básico de construcción y base del acero.");
        return r;
    }

    private static ResourceCatalogBaseline.NewRecipeDraft metalRecipe() {
        Map<String, Double> ingredients = new LinkedHashMap<>();
        ingredients.put(HEMATITE, 1.0);
        ingredients.put(ENERGY, 1.0);
        return new ResourceCatalogBaseline.NewRecipeDraft(METAL, REFINERY, ingredients, null, 0,
                "Primera fundición de la hematita.");
    }

    /** Quita un coproducto si sigue con la cantidad del borrador. */
    private void removeCoproduct(String recipeCode, String resourceCode, double draftQuantity) {
        Recipe recipe = recipe(recipeCode);
        Resource resource = resources.findByCode(resourceCode).orElse(null);
        if (recipe == null || resource == null) {
            return;
        }
        for (RecipeOutput o : List.copyOf(outputs.findByRecipeId(recipe.getId()))) {
            if (o.getResource().getId().equals(resource.getId()) && o.getQuantity() == draftQuantity) {
                outputs.delete(o);
            }
        }
    }

    private Recipe recipe(String code) {
        return recipes.findAll().stream().filter(r -> r.getCode().equals(code)).findFirst().orElse(null);
    }
}
