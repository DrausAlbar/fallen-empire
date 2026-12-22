package com.microgames.fallenempire.economy.catalog.seed;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.microgames.fallenempire.economy.catalog.MarketGroupRepository;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;

/**
 * Catálogo de economía inicial (recursos, recetas, edificios de producción y grupos de mercado): solo si la tabla de
 * recursos está vacía; después manda la herramienta de administración. Datos en ResourceCatalogBaseline.
 */
@Configuration
public class ResourceCatalogSeeder {

    @Bean
    CommandLineRunner seedResourceCatalog(ProductionBuildingRepository buildings, MarketGroupRepository groups,
                                          ResourceRepository resources, RecipeRepository recipes,
                                          RecipeInputRepository inputs) {
        return args -> ResourceCatalogBaseline.seed(buildings, groups, resources, recipes, inputs);
    }
}
