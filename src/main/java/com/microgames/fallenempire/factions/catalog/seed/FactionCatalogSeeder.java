package com.microgames.fallenempire.factions.catalog.seed;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.microgames.fallenempire.factions.catalog.FactionRepository;

/** Catálogo de facciones inicial: solo si la tabla está vacía. Datos en FactionCatalogBaseline. */
@Configuration
public class FactionCatalogSeeder {

    @Bean
    CommandLineRunner seedFactionCatalog(FactionRepository factions) {
        return args -> FactionCatalogBaseline.seed(factions);
    }
}