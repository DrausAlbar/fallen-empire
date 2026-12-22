package com.microgames.fallenempire.map.catalog.seed;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.microgames.fallenempire.map.catalog.DistrictKindRepository;
import com.microgames.fallenempire.map.catalog.GalaxyTemplateRepository;
import com.microgames.fallenempire.map.catalog.PlaceWeightRepository;
import com.microgames.fallenempire.map.catalog.PlanetSizeRepository;
import com.microgames.fallenempire.map.catalog.PlanetTypeRepository;
import com.microgames.fallenempire.map.catalog.RichnessLevelRepository;
import com.microgames.fallenempire.map.catalog.SectorTypeRepository;
import com.microgames.fallenempire.map.catalog.StarTypeRepository;
import com.microgames.fallenempire.map.catalog.TraitTypeRepository;

/**
 * Catálogo de lugares inicial (borrador de números): cada tabla solo si está vacía; después manda la herramienta de
 * administración (pestaña Lugares). Datos en PlaceCatalogBaseline.
 */
@Configuration
public class PlaceCatalogSeeder {

    @Bean
    CommandLineRunner seedPlaceCatalog(GalaxyTemplateRepository galaxies, SectorTypeRepository sectors,
                                       StarTypeRepository stars, PlanetTypeRepository planets,
                                       PlanetSizeRepository sizes, DistrictKindRepository districts,
                                       TraitTypeRepository traits, RichnessLevelRepository richness,
                                       PlaceWeightRepository weights) {
        return args -> PlaceCatalogBaseline.seed(new PlaceCatalogBaseline.Repos(galaxies, sectors, stars, planets,
                sizes, districts, traits, richness, weights));
    }
}
