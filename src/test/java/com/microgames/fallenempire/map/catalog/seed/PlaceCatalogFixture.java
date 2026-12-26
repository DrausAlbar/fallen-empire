package com.microgames.fallenempire.map.catalog.seed;

import com.microgames.fallenempire.economy.catalog.ResourceFamilyRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.seed.ResourceCatalogFixture;
import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.DistrictKindRepository;
import com.microgames.fallenempire.map.catalog.DistrictZone;
import com.microgames.fallenempire.map.catalog.DistrictZoneRepository;
import com.microgames.fallenempire.map.catalog.GalaxyTemplate;
import com.microgames.fallenempire.map.catalog.GalaxyTemplateRepository;
import com.microgames.fallenempire.map.catalog.OrbitBand;
import com.microgames.fallenempire.map.catalog.OrbitBandRepository;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.PlaceWeight;
import com.microgames.fallenempire.map.catalog.PlaceWeightRepository;
import com.microgames.fallenempire.map.catalog.PlanetSize;
import com.microgames.fallenempire.map.catalog.PlanetSizeRepository;
import com.microgames.fallenempire.map.catalog.PlanetType;
import com.microgames.fallenempire.map.catalog.PlanetTypeRepository;
import com.microgames.fallenempire.map.catalog.RichnessLevel;
import com.microgames.fallenempire.map.catalog.RichnessLevelRepository;
import com.microgames.fallenempire.map.catalog.SectorType;
import com.microgames.fallenempire.map.catalog.SectorTypeRepository;
import com.microgames.fallenempire.map.catalog.StarType;
import com.microgames.fallenempire.map.catalog.StarTypeRepository;
import com.microgames.fallenempire.map.catalog.TraitType;
import com.microgames.fallenempire.map.catalog.TraitTypeRepository;

import com.microgames.fallenempire.testsupport.MemoryTable;

/** El catálogo de lugares inicial (y el de economía, por las familias y los recursos) en tablas de memoria. */
public final class PlaceCatalogFixture {

    public final ResourceCatalogFixture economy;
    public final MemoryTable<GalaxyTemplate> galaxies = new MemoryTable<>("fe_galaxy_template", 1);
    public final MemoryTable<SectorType> sectors = new MemoryTable<>("fe_sector_type", 1);
    public final MemoryTable<StarType> stars = new MemoryTable<>("fe_star_type", 1);
    public final MemoryTable<OrbitBand> orbits = new MemoryTable<>("fe_orbit_band", 1);
    public final MemoryTable<PlanetType> planets = new MemoryTable<>("fe_planet_type", 1);
    public final MemoryTable<PlanetSize> sizes = new MemoryTable<>("fe_planet_size", 1);
    public final MemoryTable<DistrictKind> districts = new MemoryTable<>("fe_district_kind", 1);
    public final MemoryTable<DistrictZone> zones = new MemoryTable<>("fe_district_zone", 1);
    public final MemoryTable<TraitType> traits = new MemoryTable<>("fe_trait_type", 1);
    public final MemoryTable<RichnessLevel> richness = new MemoryTable<>("fe_richness_level", 1);
    public final MemoryTable<PlaceWeight> weights = new MemoryTable<>("fe_place_weight", 1);

    private PlaceCatalogFixture(ResourceCatalogFixture economy) {
        this.economy = economy;
    }

    /** Tablas sembradas con los dos catálogos iniciales. */
    public static PlaceCatalogFixture seeded() {
        PlaceCatalogFixture f = new PlaceCatalogFixture(ResourceCatalogFixture.seeded());
        f.seedAgain();
        return f;
    }

    /** Tablas vacías (con el catálogo de economía sembrado), para sembrar a mano. */
    public static PlaceCatalogFixture empty() {
        return new PlaceCatalogFixture(ResourceCatalogFixture.seeded());
    }

    /** Vuelve a pasar el seeder de lugares (no debe cambiar nada si ya hay datos). */
    public void seedAgain() {
        PlaceCatalogBaseline.seed(repos());
    }

    /** Los repositorios de las tablas de lugares. */
    public PlaceCatalogLoader.Repos repos() {
        return new PlaceCatalogLoader.Repos(galaxies.repository(GalaxyTemplateRepository.class),
                sectors.repository(SectorTypeRepository.class), stars.repository(StarTypeRepository.class),
                orbits.repository(OrbitBandRepository.class), planets.repository(PlanetTypeRepository.class),
                sizes.repository(PlanetSizeRepository.class), districts.repository(DistrictKindRepository.class),
                zones.repository(DistrictZoneRepository.class),
                traits.repository(TraitTypeRepository.class), richness.repository(RichnessLevelRepository.class),
                weights.repository(PlaceWeightRepository.class));
    }

    /** El cargador del catálogo sobre estas tablas y las del catálogo de economía. */
    public PlaceCatalogLoader loader() {
        return loader(economy.resources.repository(ResourceRepository.class));
    }

    /** El cargador con otro repositorio de recursos. */
    public PlaceCatalogLoader loader(ResourceRepository resources) {
        PlaceCatalogLoader.Repos r = repos();
        return new PlaceCatalogLoader(r.galaxies(), r.sectors(), r.stars(), r.orbits(), r.planets(), r.sizes(),
                r.districts(), r.zones(), r.traits(), r.richness(),
                economy.families.repository(ResourceFamilyRepository.class), resources, r.weights());
    }

    public PlaceCatalog catalog() {
        return PlaceCatalog.builder().galaxies(galaxies.rows()).sectors(sectors.rows()).stars(stars.rows())
                .orbits(orbits.rows()).planets(planets.rows()).sizes(sizes.rows()).districts(districts.rows())
                .zones(zones.rows()).traits(traits.rows())
                .richness(richness.rows()).families(economy.families.rows()).resources(economy.resources.rows())
                .weights(weights.rows()).build();
    }
}
