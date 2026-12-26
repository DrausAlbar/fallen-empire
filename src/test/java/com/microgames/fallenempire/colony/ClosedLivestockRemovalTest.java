package com.microgames.fallenempire.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.economy.catalog.ProductionBuilding;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.economy.catalog.Recipe;
import com.microgames.fallenempire.economy.catalog.RecipeInput;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeOutputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;

/** La retirada del criadero cerrado de un catálogo que aún lo tiene. */
class ClosedLivestockRemovalTest {

    private static final String CODE = "CON34";

    private final ColonyFixture f = new ColonyFixture(2);
    private final ClosedLivestockRemoval.Repos repos = new ClosedLivestockRemoval.Repos(
            f.types.repository(ConstructionTypeRepository.class),
            f.modifiers.repository(ConstructionModifierRepository.class),
            f.buildings.repository(ColonyBuildingRepository.class),
            f.constructions.repository(ColonyConstructionRepository.class),
            f.catalog.economy.buildings.repository(ProductionBuildingRepository.class),
            f.catalog.economy.recipes.repository(RecipeRepository.class),
            f.catalog.economy.inputs.repository(RecipeInputRepository.class),
            f.catalog.economy.outputs.repository(RecipeOutputRepository.class));
    private final int recipes = f.catalog.economy.recipes.rows().size();
    private final int inputs = f.catalog.economy.inputs.rows().size();

    /** Le añade el criadero como lo dejaba el borrador anterior. */
    ClosedLivestockRemovalTest() {
        ProductionBuilding building = repos.buildings().save(new ProductionBuilding("BLD020", "Criadero cerrado",
                "Producción primaria"));
        ResourceRepository resources = f.catalog.economy.resources.repository(ResourceRepository.class);
        Resource animal = resources.findByCode("RES014").orElseThrow();
        Recipe recipe = new Recipe("REC099", animal);
        recipe.setBuilding(building);
        recipe = repos.recipes().save(recipe);
        repos.inputs().save(new RecipeInput(recipe, resources.findByCode("RES013").orElseThrow(), 1, 1.0));
        ConstructionType t = new ConstructionType(CODE, "Criadero cerrado", ConstructionKind.PRODUCTION);
        t.setProductionBuilding("BLD020");
        t.setDistricts("*,ORB");
        t.setMaxLevel(5);
        repos.types().save(t);
    }

    @Test
    void seBorraConSuRecetaYSuEdificioDeProduccion() {
        ClosedLivestockRemoval.ensure(repos);
        assertFalse(repos.types().findByCode(CODE).isPresent());
        assertFalse(repos.buildings().findByCode("BLD020").isPresent());
        assertEquals(recipes, f.catalog.economy.recipes.rows().size());
        assertEquals(inputs, f.catalog.economy.inputs.rows().size());
        ClosedLivestockRemoval.ensure(repos);
        assertEquals(recipes, f.catalog.economy.recipes.rows().size(), "repetirlo no borra nada más");
    }

    @Test
    void elYaConstruidoSigueHastaQueNoQuedeNinguno() {
        Colony home = f.colonies.rows().isEmpty() ? null : f.colonies.rows().get(0);
        ColonyBuilding built = repos.built().save(new ColonyBuilding(home, 1, 1, CODE, 1));
        ClosedLivestockRemoval.ensure(repos);
        assertEquals("", repos.types().findByCode(CODE).orElseThrow().getDistricts(), "no se construyen más");
        assertTrue(repos.buildings().findByCode("BLD020").isPresent(), "y conserva su receta");
        repos.built().delete(built);
        ClosedLivestockRemoval.ensure(repos);
        assertFalse(repos.types().findByCode(CODE).isPresent());
        assertFalse(repos.buildings().findByCode("BLD020").isPresent());
    }
}
