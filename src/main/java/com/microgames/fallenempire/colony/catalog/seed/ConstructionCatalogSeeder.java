package com.microgames.fallenempire.colony.catalog.seed;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;

/** Catálogo de construcciones inicial: solo si está vacío; después manda la herramienta. */
@Configuration
public class ConstructionCatalogSeeder {

    @Bean
    CommandLineRunner seedConstructionCatalog(ConstructionTypeRepository types) {
        return args -> ConstructionCatalogBaseline.seed(types);
    }
}