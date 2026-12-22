package com.microgames.fallenempire.map.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.economy.catalog.ResourceFamilyRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.map.DistrictSource;
import com.microgames.fallenempire.map.DistrictSourceRepository;
import com.microgames.fallenempire.map.Galaxy;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.GalaxyService;
import com.microgames.fallenempire.map.GalaxyStore;
import com.microgames.fallenempire.map.Hyperlane;
import com.microgames.fallenempire.map.MapControl;
import com.microgames.fallenempire.map.MapSight;
import com.microgames.fallenempire.map.HyperlaneRepository;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.PlanetDistrict;
import com.microgames.fallenempire.map.PlanetDistrictRepository;
import com.microgames.fallenempire.map.PlanetRepository;
import com.microgames.fallenempire.map.PlanetTrait;
import com.microgames.fallenempire.map.PlanetTraitRepository;
import com.microgames.fallenempire.map.Sector;
import com.microgames.fallenempire.map.SectorRepository;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.map.catalog.DistrictKindRepository;
import com.microgames.fallenempire.map.catalog.GalaxyTemplateRepository;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.PlaceWeightRepository;
import com.microgames.fallenempire.map.catalog.PlanetSizeRepository;
import com.microgames.fallenempire.map.catalog.PlanetTypeRepository;
import com.microgames.fallenempire.map.catalog.RichnessLevelRepository;
import com.microgames.fallenempire.map.catalog.SectorTypeRepository;
import com.microgames.fallenempire.map.catalog.StarTypeRepository;
import com.microgames.fallenempire.map.catalog.TraitTypeRepository;
import com.microgames.fallenempire.map.catalog.seed.PlaceCatalogFixture;
import com.microgames.fallenempire.map.generation.GalaxyGenerator;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Pantalla del mapa: todos ven estrellas y rutas; los planetas, solo el personal y quien tenga visión del sistema. */
class GalaxyViewServiceTest {

    private static final long GAME_ID = 5L;
    private static final long PLAYER = 9L;

    private final PlaceCatalogFixture f = PlaceCatalogFixture.seeded();
    private final MemoryTable<Galaxy> galaxies = new MemoryTable<>("fe_galaxy", 1);
    private final MemoryTable<Sector> sectors = new MemoryTable<>("fe_sector", 1);
    private final MemoryTable<StarSystem> systems = new MemoryTable<>("fe_star_system", 1);
    private final MemoryTable<Hyperlane> lanes = new MemoryTable<>("fe_hyperlane", 1);
    private final MemoryTable<Planet> planets = new MemoryTable<>("fe_planet", 1);
    private final MemoryTable<PlanetDistrict> districts = new MemoryTable<>("fe_planet_district", 1);
    private final MemoryTable<DistrictSource> sources = new MemoryTable<>("fe_district_source", 1);
    private final MemoryTable<PlanetTrait> traits = new MemoryTable<>("fe_planet_trait", 1);
    private Set<Long> seen = Set.of();
    private MapControl.Owners owners = MapControl.Owners.NONE;

    private final GalaxyViewService service;

    GalaxyViewServiceTest() throws Exception {
        Game game = new Game();
        Field id = Game.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(game, GAME_ID);
        new GalaxyStore(new GalaxyStore.Repos(galaxies.repository(GalaxyRepository.class),
                sectors.repository(SectorRepository.class), systems.repository(StarSystemRepository.class),
                lanes.repository(HyperlaneRepository.class), planets.repository(PlanetRepository.class),
                districts.repository(PlanetDistrictRepository.class), sources.repository(DistrictSourceRepository.class),
                traits.repository(PlanetTraitRepository.class)))
                .save(game, GalaxyGenerator.generate(f.catalog(), "GAL01", 4, 3L, GalaxyService.NAMES));
        PlaceCatalogLoader loader = new PlaceCatalogLoader(f.galaxies.repository(GalaxyTemplateRepository.class),
                f.sectors.repository(SectorTypeRepository.class), f.stars.repository(StarTypeRepository.class),
                f.planets.repository(PlanetTypeRepository.class), f.sizes.repository(PlanetSizeRepository.class),
                f.districts.repository(DistrictKindRepository.class), f.traits.repository(TraitTypeRepository.class),
                f.richness.repository(RichnessLevelRepository.class),
                f.economy.families.repository(ResourceFamilyRepository.class),
                f.economy.resources.repository(ResourceRepository.class),
                f.weights.repository(PlaceWeightRepository.class));
        MapSight sight = (gameId, userId) -> seen;
        service = new GalaxyViewService(galaxies.repository(GalaxyRepository.class),
                sectors.repository(SectorRepository.class), systems.repository(StarSystemRepository.class),
                lanes.repository(HyperlaneRepository.class), planets.repository(PlanetRepository.class),
                districts.repository(PlanetDistrictRepository.class), sources.repository(DistrictSourceRepository.class),
                traits.repository(PlanetTraitRepository.class), loader, sight, (gameId, userId) -> java.util.List.of(),
                (gameId, userId) -> owners);
    }

    @Test
    void todosConocenEstrellasSectoresYRutas() {
        GalaxyViews.GalaxyPage page = service.page(GAME_ID, "Colonias", PLAYER, false).orElseThrow();
        assertEquals(sectors.rows().size(), page.sectors().size());
        assertEquals(systems.rows().size(), page.systems().size());
        assertEquals(lanes.rows().size(), page.lanes().size());
        assertTrue(page.systems().stream().noneMatch(GalaxyViews.SystemView::visible));
        assertTrue(page.systems().stream().noneMatch(GalaxyViews.SystemView::home), "sin visión no se ven los natales");
        assertTrue(page.systems().stream().allMatch(s -> s.color().startsWith("#") && !s.starName().isBlank()));
        assertEquals(4, page.systems().stream().filter(GalaxyViews.SystemView::station).count(),
                "una estación en el núcleo imperial y otra en cada zona de facción, aunque no se vean");
    }

    @Test
    void elPersonalLoVeTodo() {
        GalaxyViews.GalaxyPage page = service.page(GAME_ID, "Colonias", PLAYER, true).orElseThrow();
        assertTrue(page.seesAll());
        assertEquals(4, page.systems().stream().filter(GalaxyViews.SystemView::home).count());
        long home = page.systems().stream().filter(GalaxyViews.SystemView::home).findFirst().orElseThrow().id();
        GalaxyViews.SystemDetail d = service.system(GAME_ID, home, PLAYER, true).orElseThrow();
        assertTrue(d.visible());
        GalaxyViews.BodyView natal = d.bodies().stream().filter(GalaxyViews.BodyView::home).findFirst().orElseThrow();
        assertEquals(14, natal.districts().stream().mapToLong(x -> x.sources().size()).sum(), "una fuente de cada");
        assertTrue(natal.districts().stream().flatMap(x -> x.sources().stream()).allMatch(s -> s.stars() > 0));
    }

    @Test
    void unJugadorSoloVeLosPlanetasDeLosSistemasQueVe() {
        long first = systems.rows().get(0).getId();
        GalaxyViews.SystemDetail hidden = service.system(GAME_ID, first, PLAYER, false).orElseThrow();
        assertFalse(hidden.visible());
        assertTrue(hidden.bodies().isEmpty());
        seen = Set.of(first);
        GalaxyViews.SystemDetail shown = service.system(GAME_ID, first, PLAYER, false).orElseThrow();
        assertTrue(shown.visible());
        assertFalse(shown.bodies().isEmpty());
        assertTrue(service.page(GAME_ID, "Colonias", PLAYER, false).orElseThrow().systems().stream()
                .filter(GalaxyViews.SystemView::visible).allMatch(s -> s.id() == first));
    }

    @Test
    void elMapaEnsenaQuienDominaCadaSectorYLosSistemasQueSeVen() {
        owners = new MapControl.Owners(7, java.util.Map.of(7L, "yo", 8L, "Rival"));
        sectors.rows().get(0).setControllerId(7L);
        sectors.rows().get(1).setControllerId(8L);
        StarSystem a = systems.rows().get(0);
        StarSystem b = systems.rows().get(1);
        a.setControllerId(8L);
        b.setControllerId(8L);
        seen = Set.of(a.getId());
        GalaxyViews.GalaxyPage page = service.page(GAME_ID, "Colonias", PLAYER, false).orElseThrow();
        assertEquals("mine", page.sectors().get(0).control());
        assertEquals("Dominado por ti", page.sectors().get(0).controlLabel());
        assertEquals("other", page.sectors().get(1).control());
        assertEquals("Dominado por Rival", page.sectors().get(1).controlLabel());
        assertEquals("", page.sectors().get(2).control());
        GalaxyViews.SystemView sa = page.systems().stream().filter(s -> s.id() == a.getId()).findFirst().orElseThrow();
        GalaxyViews.SystemView sb = page.systems().stream().filter(s -> s.id() == b.getId()).findFirst().orElseThrow();
        assertEquals("other", sa.control());
        assertEquals("", sb.control(), "el control de un sistema solo se ve con visión");
    }

    @Test
    void otraPartidaNoVeEsteMapa() {
        assertTrue(service.page(GAME_ID + 1, "Otra", PLAYER, true).isEmpty());
        assertTrue(service.system(GAME_ID + 1, systems.rows().get(0).getId(), PLAYER, true).isEmpty());
    }
}
