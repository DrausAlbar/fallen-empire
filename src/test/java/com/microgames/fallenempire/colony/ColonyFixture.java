package com.microgames.fallenempire.colony;

import java.util.List;
import java.lang.reflect.Field;
import java.time.Instant;

import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.catalog.seed.ConstructionCatalogBaseline;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.EmpireLogEntry;
import com.microgames.fallenempire.game.engine.EmpireLogRepository;
import com.microgames.fallenempire.game.engine.GameEvent;
import com.microgames.fallenempire.game.engine.GameEventQueue;
import com.microgames.fallenempire.game.engine.GameEventRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.rules.ColonyRules;
import com.microgames.fallenempire.map.DistrictSource;
import com.microgames.fallenempire.map.DistrictSourceRepository;
import com.microgames.fallenempire.map.Galaxy;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.GalaxyService;
import com.microgames.fallenempire.map.GalaxyStore;
import com.microgames.fallenempire.map.Hyperlane;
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
import com.microgames.fallenempire.map.catalog.seed.PlaceCatalogFixture;
import com.microgames.fallenempire.map.generation.GalaxyGenerator;
import com.microgames.fallenempire.testsupport.MemoryTable;

/**
 * Una partida de colonias en memoria para los tests: galaxia generada (plantilla GAL01), catálogos sembrados
 * (lugares, economía, construcciones) y todas las tablas del modo colonias, con sus piezas montadas.
 */
public final class ColonyFixture {

    public static final long GAME_ID = 5L;
    public static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");

    public final PlaceCatalogFixture catalog = PlaceCatalogFixture.seeded();
    public final MemoryTable<GamePlayer> players = new MemoryTable<>("fe_game_player", 1);
    public final MemoryTable<Galaxy> galaxies = new MemoryTable<>("fe_galaxy", 1);
    public final MemoryTable<Sector> sectors = new MemoryTable<>("fe_sector", 1);
    public final MemoryTable<StarSystem> systems = new MemoryTable<>("fe_star_system", 1);
    public final MemoryTable<Planet> planets = new MemoryTable<>("fe_planet", 1);
    public final MemoryTable<PlanetDistrict> districts = new MemoryTable<>("fe_planet_district", 1);
    public final MemoryTable<DistrictSource> sources = new MemoryTable<>("fe_district_source", 1);
    public final MemoryTable<Hyperlane> lanes = new MemoryTable<>("fe_hyperlane", 1);
    public final MemoryTable<Empire> empires = new MemoryTable<>("fe_empire", 1);
    public final MemoryTable<Colony> colonies = new MemoryTable<>("fe_colony", 1);
    public final MemoryTable<EmpireLogEntry> logs = new MemoryTable<>("fe_empire_log", 1);
    public final MemoryTable<GameEvent> events = new MemoryTable<>("fe_game_event", 1);
    public final MemoryTable<ConstructionType> types = new MemoryTable<>("fe_construction_type", 1);
    public final MemoryTable<ColonyBuilding> buildings = new MemoryTable<>("fe_colony_building", 1);
    public final MemoryTable<ColonyConstruction> constructions = new MemoryTable<>("fe_colony_construction", 1);
    public final MemoryTable<ColonyStock> stocks = new MemoryTable<>("fe_colony_stock", 1);
    public final MemoryTable<SystemBase> systemBases = new MemoryTable<>("fe_system_base", 1);

    public final Game game = new Game();
    public final EmpireLog log;
    public final GameEventQueue queue;
    public final EmpireFounding founding;
    public final ColonySites sites;
    public final ConstructionOrders orders;
    public final ColonyStocks warehouse;
    public final ColonyEconomy economy;
    public final StarterColony starter;
    public final ColonyProductionStep production;
    public final ColonyPopulationStep population;

    public ColonyFixture(int seats) {
        try {
            Field id = Game.class.getDeclaredField("id");
            id.setAccessible(true);
            id.set(game, GAME_ID);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        game.setColony(ColonyRules.standard("GAL01"));
        game.setMaxPlayers(seats);
        game.setClockRealAt(NOW);
        new GalaxyStore(new GalaxyStore.Repos(galaxies.repository(GalaxyRepository.class),
                sectors.repository(SectorRepository.class), systems.repository(StarSystemRepository.class),
                lanes.repository(HyperlaneRepository.class),
                planets.repository(PlanetRepository.class), districts.repository(PlanetDistrictRepository.class),
                sources.repository(DistrictSourceRepository.class),
                new MemoryTable<PlanetTrait>("fe_planet_trait", 1).repository(PlanetTraitRepository.class)))
                .save(game, GalaxyGenerator.generate(catalog.catalog(), "GAL01", seats, 7L, GalaxyService.NAMES));
        ConstructionCatalogBaseline.seed(types.repository(ConstructionTypeRepository.class));
        log = new EmpireLog(logs.repository(EmpireLogRepository.class), players.repository(GamePlayerRepository.class));
        queue = new GameEventQueue(events.repository(GameEventRepository.class));
        founding = new EmpireFounding(players.repository(GamePlayerRepository.class),
                galaxies.repository(GalaxyRepository.class), sectors.repository(SectorRepository.class),
                planets.repository(PlanetRepository.class), empires.repository(EmpireRepository.class),
                colonies.repository(ColonyRepository.class), log, java.util.List.of());
        sites = new ColonySites(districts.repository(PlanetDistrictRepository.class),
                sources.repository(DistrictSourceRepository.class),
                catalog.economy.resources.repository(ResourceRepository.class));
        orders = new ConstructionOrders(types.repository(ConstructionTypeRepository.class),
                buildings.repository(ColonyBuildingRepository.class),
                constructions.repository(ColonyConstructionRepository.class),
                empires.repository(EmpireRepository.class), sites, queue, log,
                List.of(new MoonColonyEffect(planets.repository(PlanetRepository.class),
                                colonies.repository(ColonyRepository.class), log),
                        new SystemBaseEffect(systemBases.repository(SystemBaseRepository.class), log)));
        warehouse = new ColonyStocks(colonies.repository(ColonyRepository.class),
                stocks.repository(ColonyStockRepository.class), buildings.repository(ColonyBuildingRepository.class),
                types.repository(ConstructionTypeRepository.class));
        economy = new ColonyEconomy(types.repository(ConstructionTypeRepository.class),
                catalog.economy.recipes.repository(RecipeRepository.class),
                catalog.economy.inputs.repository(RecipeInputRepository.class),
                catalog.economy.resources.repository(ResourceRepository.class),
                buildings.repository(ColonyBuildingRepository.class));
        starter = new StarterColony(colonies.repository(ColonyRepository.class), warehouse);
        production = new ColonyProductionStep(colonies.repository(ColonyRepository.class),
                buildings.repository(ColonyBuildingRepository.class), sites,
                sources.repository(DistrictSourceRepository.class),
                catalog.economy.buildings.repository(ProductionBuildingRepository.class), warehouse, economy);
        population = new ColonyPopulationStep(colonies.repository(ColonyRepository.class),
                empires.repository(EmpireRepository.class), warehouse, economy);
    }

    public GamePlayer join(long userId) {
        GamePlayer p = new GamePlayer();
        p.setGame(game);
        p.setUserId(userId);
        return players.repository(GamePlayerRepository.class).save(p);
    }

    /** Un jugador con su imperio en el primer sector inicial libre; devuelve su colonia natal. */
    public Colony homeColony(long userId) {
        GamePlayer p = join(userId);
        Sector free = founding.startSectors(game).stream()
                .filter(s -> !founding.taken(game).contains(s.getId())).findFirst().orElseThrow();
        founding.choose(game, p, free.getId(), NOW);
        return colonies.rows().stream().filter(c -> c.getOwner() == p).findFirst().orElseThrow();
    }

    /** La posición del primer distrito del planeta de la colonia cuya fuente es ese recurso. */
    public int positionWithSource(Colony colony, String resourceCode) {
        return districts.rows().stream().filter(d -> d.getPlanet() == colony.getPlanet())
                .filter(d -> sources.rows().stream().anyMatch(s -> s.getDistrict() == d
                        && s.getResourceCode().equals(resourceCode)))
                .findFirst().orElseThrow().getPosition();
    }
}