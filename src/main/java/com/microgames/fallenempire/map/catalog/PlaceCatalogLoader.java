package com.microgames.fallenempire.map.catalog;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.economy.catalog.ResourceFamilyRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;

/** Lee el catálogo de lugares entero (con las familias y los recursos) y lo deja en una foto {@link PlaceCatalog}. */
@Component
public class PlaceCatalogLoader {

    private final GalaxyTemplateRepository galaxies;
    private final SectorTypeRepository sectors;
    private final StarTypeRepository stars;
    private final PlanetTypeRepository planets;
    private final PlanetSizeRepository sizes;
    private final DistrictKindRepository districts;
    private final TraitTypeRepository traits;
    private final RichnessLevelRepository richness;
    private final ResourceFamilyRepository families;
    private final ResourceRepository resources;
    private final PlaceWeightRepository weights;

    public PlaceCatalogLoader(GalaxyTemplateRepository galaxies, SectorTypeRepository sectors,
                              StarTypeRepository stars, PlanetTypeRepository planets, PlanetSizeRepository sizes,
                              DistrictKindRepository districts, TraitTypeRepository traits,
                              RichnessLevelRepository richness, ResourceFamilyRepository families,
                              ResourceRepository resources, PlaceWeightRepository weights) {
        this.galaxies = galaxies;
        this.sectors = sectors;
        this.stars = stars;
        this.planets = planets;
        this.sizes = sizes;
        this.districts = districts;
        this.traits = traits;
        this.richness = richness;
        this.families = families;
        this.resources = resources;
        this.weights = weights;
    }

    @Transactional(readOnly = true)
    public PlaceCatalog load() {
        return PlaceCatalog.of(galaxies.findAll(), sectors.findAll(), stars.findAll(), planets.findAll(),
                sizes.findAll(), districts.findAll(), traits.findAll(), richness.findAll(), families.findAll(),
                resources.findAll(), weights.findAll());
    }
}