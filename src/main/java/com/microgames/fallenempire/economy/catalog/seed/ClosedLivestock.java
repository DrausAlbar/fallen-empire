package com.microgames.fallenempire.economy.catalog.seed;

import com.microgames.fallenempire.economy.catalog.ProductionBuilding;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.economy.catalog.Recipe;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeOutputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;

/**
 * El criadero cerrado, retirado el 25-12-2026 (decisión del usuario): el ganado sale solo de la granja. Borra su edificio
 * de producción y su receta de los catálogos que lo tienen; sin él no hace nada. Lo llama colony.ClosedLivestockRemoval
 * cuando ya no queda ninguna construcción que lo use.
 */
public final class ClosedLivestock {

    public static final String BUILDING = "BLD020";

    private ClosedLivestock() {
    }

    public static void remove(ProductionBuildingRepository buildings, RecipeRepository recipes,
                              RecipeInputRepository inputs, RecipeOutputRepository outputs) {
        ProductionBuilding building = buildings.findByCode(BUILDING).orElse(null);
        if (building == null) {
            return;
        }
        recipes.findAll().stream().filter(r -> r.getBuilding() != null
                && building.getId().equals(r.getBuilding().getId())).forEach(r -> remove(r, recipes, inputs, outputs));
        buildings.delete(building);
    }

    private static void remove(Recipe r, RecipeRepository recipes, RecipeInputRepository inputs,
                               RecipeOutputRepository outputs) {
        inputs.deleteAll(inputs.findByRecipeId(r.getId()));
        outputs.deleteAll(outputs.findByRecipeId(r.getId()));
        recipes.delete(r);
    }
}
