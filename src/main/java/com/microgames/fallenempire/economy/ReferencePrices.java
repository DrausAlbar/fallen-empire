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
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.rules.PriceModel;

/** Precio de referencia de cada recurso, calculado del catálogo con {@link PriceModel} (P5c). */
@Component
public class ReferencePrices {

    private final ResourceRepository resources;
    private final RecipeRepository recipes;
    private final RecipeInputRepository inputs;

    public ReferencePrices(ResourceRepository resources, RecipeRepository recipes, RecipeInputRepository inputs) {
        this.resources = resources;
        this.recipes = recipes;
        this.inputs = inputs;
    }

    /** Precio de referencia por código de recurso. */
    @Transactional(readOnly = true)
    public Map<String, Double> prices() {
        Map<Long, List<RecipeInput>> byRecipe = new HashMap<>();
        inputs.findAll().forEach(i -> byRecipe.computeIfAbsent(i.getRecipe().getId(), k -> new ArrayList<>()).add(i));
        return PriceModel.prices(nodes(resources.findAll(), recipes.findAll(), byRecipe));
    }

    /** El catálogo en la forma que lee el modelo de precios. */
    public static Map<String, PriceModel.Node> nodes(List<Resource> all, List<Recipe> allRecipes,
                                                     Map<Long, List<RecipeInput>> byRecipe) {
        Map<Long, Recipe> recipeByProduct = new HashMap<>();
        allRecipes.forEach(r -> recipeByProduct.put(r.getProduct().getId(), r));
        Map<String, PriceModel.Node> out = new HashMap<>();
        for (Resource r : all) {
            Recipe recipe = recipeByProduct.get(r.getId());
            if (recipe == null) {
                out.put(r.getCode(), PriceModel.Node.raw(r.getBasePrice()));
            } else {
                List<PriceModel.Input> ins = byRecipe.getOrDefault(recipe.getId(), List.of()).stream()
                        .map(i -> new PriceModel.Input(i.getResource().getCode(), i.getQuantity())).toList();
                out.put(r.getCode(), new PriceModel.Node(null, true, recipe.getOutputQuantity(), ins));
            }
        }
        return out;
    }
}