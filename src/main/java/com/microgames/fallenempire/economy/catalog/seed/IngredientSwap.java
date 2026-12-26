package com.microgames.fallenempire.economy.catalog.seed;

import java.util.List;

import com.microgames.fallenempire.economy.catalog.Recipe;
import com.microgames.fallenempire.economy.catalog.RecipeInput;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;

/** Cambio de un ingrediente por otro en una receta ya guardada, para los pasos que actualizan el catálogo. */
final class IngredientSwap {

    private IngredientSwap() {
    }

    /** Lo cambia en su sitio y con su cantidad, si la receta aún lleva el antiguo y no el nuevo. */
    static void apply(Recipe recipe, String oldCode, String newCode, ResourceRepository resources,
                      RecipeInputRepository inputs) {
        Resource before = resources.findByCode(oldCode).orElse(null);
        Resource after = resources.findByCode(newCode).orElse(null);
        if (recipe == null || before == null || after == null) {
            return;
        }
        List<RecipeInput> current = List.copyOf(inputs.findByRecipeId(recipe.getId()));
        if (current.stream().anyMatch(i -> i.getResource().getId().equals(after.getId()))) {
            return;
        }
        for (RecipeInput i : current) {
            if (i.getResource().getId().equals(before.getId())) {
                inputs.delete(i);
                inputs.save(new RecipeInput(recipe, after, i.getPosition(), i.getQuantity()));
            }
        }
    }
}
