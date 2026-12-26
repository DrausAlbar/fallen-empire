package com.microgames.fallenempire.economy.catalog.seed;

import java.util.Map;

import com.microgames.fallenempire.economy.catalog.Recipe;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;

/**
 * El carbono sale del grafito, en la planta química (25-12-2026, decisión del usuario). Durante unas horas del mismo día
 * salió de productos agrícolas: este paso devuelve al grafito los catálogos que se guardaron así. Los reconoce por la
 * nota de aquella receta y la cambia, así que solo actúa una vez y respeta lo que después edite el personal.
 */
final class CarbonFromGraphite {

    private static final String GRAPHITE = "RES007";
    private static final String CARBON = "RES012";
    private static final String CROPS = "RES015";
    private static final String CARBON_RECIPE = "REC045";

    static final String GRAPHITE_NOTES = "Se refina en carbono (REC045).";
    static final String CARBON_NOTES = "Se obtiene del grafito (REC045).";
    static final String RECIPE_NOTES = "Añadida: el carbono se refina del grafito.";
    /** Notas de cuando salía de productos agrícolas. */
    static final String CROPS_RECIPE_NOTES = "El carbono se obtiene carbonizando productos agrícolas.";
    static final String CROPS_GRAPHITE_NOTES = "Sin uso por ahora: el carbono sale de productos agrícolas (REC045).";
    static final String CROPS_CARBON_NOTES = "Se obtiene de productos agrícolas (REC045).";

    private CarbonFromGraphite() {
    }

    static void ensure(ResourceRepository resources, RecipeRepository recipes, RecipeInputRepository inputs) {
        Recipe carbon = recipes.findAll().stream().filter(r -> r.getCode().equals(CARBON_RECIPE)).findFirst()
                .orElse(null);
        if (carbon == null || !CROPS_RECIPE_NOTES.equals(carbon.getNotes())) {
            return;
        }
        IngredientSwap.apply(carbon, CROPS, GRAPHITE, resources, inputs);
        carbon.setNotes(RECIPE_NOTES);
        recipes.save(carbon);
        restoreNotes(resources, Map.of(CROPS_GRAPHITE_NOTES, GRAPHITE_NOTES, CROPS_CARBON_NOTES, CARBON_NOTES));
    }

    /** Las notas del grafito y del carbono, si nadie las ha cambiado. */
    private static void restoreNotes(ResourceRepository resources, Map<String, String> oldToNew) {
        for (String code : new String[] {GRAPHITE, CARBON}) {
            resources.findByCode(code).filter(r -> r.getNotes() != null && oldToNew.containsKey(r.getNotes()))
                    .ifPresent(r -> {
                        r.setNotes(oldToNew.get(r.getNotes()));
                        resources.save(r);
                    });
        }
    }
}
