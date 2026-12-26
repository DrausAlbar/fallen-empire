package com.microgames.fallenempire.economy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.economy.catalog.Recipe;
import com.microgames.fallenempire.economy.catalog.RecipeInput;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeOutput;
import com.microgames.fallenempire.economy.catalog.RecipeOutputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.economy.rules.PriceModel;
import com.microgames.fallenempire.economy.rules.ProcessingCost;

/** Precio de referencia de cada recurso, calculado del catálogo con {@link PriceModel} (P5c). */
@Component
public class ReferencePrices {

    /** La energía: su precio base cuenta en el gasto de fabricar. */
    public static final String ENERGY = "RES001";

    private final ResourceRepository resources;
    private final RecipeRepository recipes;
    private final RecipeInputRepository inputs;
    private final RecipeOutputRepository outputs;

    public ReferencePrices(ResourceRepository resources, RecipeRepository recipes, RecipeInputRepository inputs,
                           RecipeOutputRepository outputs) {
        this.outputs = outputs;
        this.resources = resources;
        this.recipes = recipes;
        this.inputs = inputs;
    }

    /** Precio de referencia por código de recurso. */
    @Transactional(readOnly = true)
    public Map<String, Double> prices() {
        Map<Long, List<RecipeInput>> byRecipe = new HashMap<>();
        inputs.findAll().forEach(i -> byRecipe.computeIfAbsent(i.getRecipe().getId(), k -> new ArrayList<>()).add(i));
        return PriceModel.prices(nodes(resources.findAll(), recipes.findAll(), byRecipe,
                RecipeOutput.byRecipe(outputs.findAll())));
    }

    /**
     * El catálogo en la forma que lee el modelo de precios. Un recurso que se extrae vale su precio base aunque también
     * tenga receta (la granja hidropónica hace vegetal con agua): la receta es otra forma de conseguirlo.
     */
    public static Map<String, PriceModel.Node> nodes(List<Resource> all, List<Recipe> allRecipes,
                                                     Map<Long, List<RecipeInput>> byRecipe) {
        return nodes(all, allRecipes, byRecipe, Map.of());
    }

    /**
     * Con los coproductos de cada receta (por id de receta). La energía escrita como ingrediente no cuenta: la gasta el
     * edificio, no el lote, y va en {@link ProcessingCost}.
     */
    public static Map<String, PriceModel.Node> nodes(List<Resource> all, List<Recipe> allRecipes,
                                                     Map<Long, List<RecipeInput>> byRecipe,
                                                     Map<Long, List<RecipeOutput>> outputsByRecipe) {
        Map<Long, Recipe> recipeByProduct = new HashMap<>();
        allRecipes.forEach(r -> recipeByProduct.put(r.getProduct().getId(), r));
        double energyPrice = energyPrice(all);
        Map<String, PriceModel.Node> out = new HashMap<>();
        for (Resource r : all) {
            Recipe recipe = recipeByProduct.get(r.getId());
            if (recipe == null || r.getExtractionBuilding() != null) {
                out.put(r.getCode(), PriceModel.Node.raw(r.getBasePrice()));
            } else {
                List<PriceModel.Input> ins = byRecipe.getOrDefault(recipe.getId(), List.of()).stream()
                        .filter(i -> i.getResource().getScope() != ResourceScope.COLONY)
                        .map(i -> new PriceModel.Input(i.getResource().getCode(), i.getQuantity())).toList();
                List<PriceModel.Input> cops = outputsByRecipe.getOrDefault(recipe.getId(), List.of()).stream()
                        .map(o -> new PriceModel.Input(o.getResource().getCode(), o.getQuantity())).toList();
                out.put(r.getCode(), PriceModel.Node.made(recipe.getOutputQuantity(), ins, cops,
                        ProcessingCost.perLot(r.getTier(), recipe.getPulsesPerBatch(), energyPrice),
                        ProcessingCost.valueAdded(r.getTier())));
            }
        }
        return out;
    }

    private static double energyPrice(List<Resource> all) {
        return all.stream().filter(r -> ENERGY.equals(r.getCode()) && r.getBasePrice() != null)
                .mapToDouble(Resource::getBasePrice).findFirst().orElse(PriceModel.DEFAULT_BASE_PRICE);
    }
}