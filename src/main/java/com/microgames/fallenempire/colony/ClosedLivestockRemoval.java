package com.microgames.fallenempire.colony;

import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeOutputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.seed.ClosedLivestock;

/**
 * Retira el criadero cerrado de los catálogos ya cargados (25-12-2026): su construcción, su receta y su edificio de
 * producción. Si alguna colonia lo tiene construido o en obras, sigue funcionando, pero ya no se puede construir ni
 * ampliar, y se borra en el primer arranque en que no quede ninguno.
 */
@Configuration
public class ClosedLivestockRemoval {

    /** Los repositorios que toca. */
    record Repos(ConstructionTypeRepository types, ConstructionModifierRepository modifiers,
                 ColonyBuildingRepository built, ColonyConstructionRepository queued,
                 ProductionBuildingRepository buildings, RecipeRepository recipes, RecipeInputRepository inputs,
                 RecipeOutputRepository outputs) {
    }

    @Bean
    CommandLineRunner removeClosedLivestock(ConstructionTypeRepository types, ConstructionModifierRepository modifiers,
                                            ColonyBuildingRepository built, ColonyConstructionRepository queued,
                                            ProductionBuildingRepository buildings, RecipeRepository recipes,
                                            RecipeInputRepository inputs, RecipeOutputRepository outputs) {
        return args -> ensure(new Repos(types, modifiers, built, queued, buildings, recipes, inputs, outputs));
    }

    static void ensure(Repos r) {
        List<ConstructionType> farms = r.types().findAll().stream()
                .filter(t -> ClosedLivestock.BUILDING.equals(t.getProductionBuilding())).toList();
        List<ConstructionType> used = farms.stream().filter(t -> inUse(t, r)).toList();
        farms.stream().filter(t -> !used.contains(t)).forEach(t -> delete(t, r));
        used.forEach(t -> close(t, r));
        if (used.isEmpty()) {
            ClosedLivestock.remove(r.buildings(), r.recipes(), r.inputs(), r.outputs());
        }
    }

    private static boolean inUse(ConstructionType t, Repos r) {
        return r.built().existsByTypeCode(t.getCode()) || r.queued().existsByTypeCode(t.getCode());
    }

    private static void delete(ConstructionType t, Repos r) {
        r.modifiers().deleteAll(r.modifiers().findByConstructionCode(t.getCode()));
        r.types().delete(t);
    }

    /** Sin ningún distrito donde construirlo. */
    private static void close(ConstructionType t, Repos r) {
        t.setDistricts("");
        r.types().save(t);
    }
}
