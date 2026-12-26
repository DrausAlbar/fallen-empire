package com.microgames.fallenempire.map.catalog;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.economy.catalog.ResourceFamilyRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;

/** Lee el catálogo de lugares entero (con las familias y los recursos) y lo deja en una foto {@link PlaceCatalog}. */
@Component
public class PlaceCatalogLoader {

    /** Los repositorios del catálogo de lugares (sin los de economía). */
    public record Repos(GalaxyTemplateRepository galaxies, SectorTypeRepository sectors, StarTypeRepository stars,
                        OrbitBandRepository orbits, PlanetTypeRepository planets, PlanetSizeRepository sizes,
                        DistrictKindRepository districts,
                        DistrictZoneRepository zones, TraitTypeRepository traits, RichnessLevelRepository richness,
                        PlaceWeightRepository weights) {
    }

    private final Repos r;
    private final ResourceFamilyRepository families;
    private final ResourceRepository resources;

    public PlaceCatalogLoader(GalaxyTemplateRepository galaxies, SectorTypeRepository sectors,
                              StarTypeRepository stars, OrbitBandRepository orbits, PlanetTypeRepository planets,
                              PlanetSizeRepository sizes, DistrictKindRepository districts,
                              DistrictZoneRepository zones,
                              TraitTypeRepository traits, RichnessLevelRepository richness,
                              ResourceFamilyRepository families, ResourceRepository resources,
                              PlaceWeightRepository weights) {
        this.r = new Repos(galaxies, sectors, stars, orbits, planets, sizes, districts, zones, traits,
                richness, weights);
        this.families = families;
        this.resources = resources;
    }

    @Transactional(readOnly = true)
    public PlaceCatalog load() {
        return PlaceCatalog.builder().galaxies(r.galaxies().findAll()).sectors(r.sectors().findAll())
                .stars(r.stars().findAll()).orbits(r.orbits().findAll()).planets(r.planets().findAll())
                .sizes(r.sizes().findAll()).districts(r.districts().findAll())
                .zones(r.zones().findAll()).traits(r.traits().findAll())
                .richness(r.richness().findAll()).families(families.findAll()).resources(resources.findAll())
                .weights(r.weights().findAll()).build();
    }
}
