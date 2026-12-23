package com.microgames.fallenempire.colony.view;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyBuildingRepository;
import com.microgames.fallenempire.colony.ColonyConstructionRepository;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.colony.SystemBaseRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.diplomacy.AllianceMember;
import com.microgames.fallenempire.diplomacy.AllianceMemberRepository;
import com.microgames.fallenempire.diplomacy.rules.Relations;
import com.microgames.fallenempire.economy.catalog.ResourceFamilyRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.factions.catalog.Faction;
import com.microgames.fallenempire.factions.catalog.FactionRepository;
import com.microgames.fallenempire.factions.catalog.seed.FactionCatalogBaseline;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.fleet.MapFleetShip;
import com.microgames.fallenempire.fleet.MapFleetShipRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.logistics.LogisticsOrder;
import com.microgames.fallenempire.logistics.LogisticsOrderRepository;
import com.microgames.fallenempire.map.DistrictSourceRepository;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.HyperlaneRepository;
import com.microgames.fallenempire.map.MapControl;
import com.microgames.fallenempire.map.MapFleets;
import com.microgames.fallenempire.map.PlanetDistrictRepository;
import com.microgames.fallenempire.map.PlanetRepository;
import com.microgames.fallenempire.map.PlanetTrait;
import com.microgames.fallenempire.map.PlanetTraitRepository;
import com.microgames.fallenempire.map.SectorRepository;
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
import com.microgames.fallenempire.map.view.GalaxyViewService;
import com.microgames.fallenempire.player.PlayerAccount;
import com.microgames.fallenempire.player.PlayerAccountRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;
import com.microgames.fallenempire.victory.ControlStep;
import com.microgames.fallenempire.warfare.ColonyDefenses;
import com.microgames.fallenempire.warfare.Encounter;
import com.microgames.fallenempire.warfare.EncounterRepository;
import com.microgames.fallenempire.warfare.view.SiegeViewService;

/**
 * Montaje común de los tests de la web de colonias: una partida con dos jugadores con dominio (Ana, 100, y Berto,
 * 200), sus colonias natales y los servicios de vista sobre tablas en memoria. El jugador 100 ve los sistemas de
 * {@link #seen}.
 */
final class DomainViewFixture {

    static final long ANA = 100;
    static final long BERTO = 200;

    final ColonyFixture f = new ColonyFixture(2);
    final Colony ana = f.homeColony(ANA);
    final Colony berto = f.homeColony(BERTO);
    final MemoryTable<PlayerAccount> accounts = new MemoryTable<>("fe_player_account", 1);
    final MemoryTable<AllianceMember> members = new MemoryTable<>("fe_alliance_member", 1);
    final MemoryTable<MapFleet> fleets = new MemoryTable<>("fe_map_fleet", 1);
    final MemoryTable<Faction> factions = new MemoryTable<>("fe_faction", 1);
    final MemoryTable<Encounter> encounters = new MemoryTable<>("fe_encounter", 1);
    final MemoryTable<LogisticsOrder> logistics = new MemoryTable<>("fe_logistics_order", 1);
    final MemoryTable<MapFleetShip> fleetShips = new MemoryTable<>("fe_map_fleet_ship", 1);
    /** Relaciones entre jugadores (lo que diría la diplomacia): por defecto, todos contra todos. */
    Relations relations = Relations.freeForAll();
    /** Flotas que daría el paquete de flotas al mapa. */
    final List<MapFleets.Marker> markers = new ArrayList<>();
    /** Sistemas que ve el jugador que mira (lo que diría la visión). */
    Set<Long> seen = Set.of();

    final PlaceCatalogLoader loader;
    final DomainFrameService frames;
    final ColoniesViewService colonies;
    final DomainViewService domains;
    final GalaxyMapService maps;
    final SummaryViewService summaries;
    final SystemViewService systems;

    DomainViewFixture() {
        account(ANA, "Ana");
        account(BERTO, "Berto");
        MemoryTable<Game> games = new MemoryTable<>("fe_game", 1);
        games.repository(GameRepository.class).save(f.game);
        var c = f.catalog;
        ResourceRepository resources = c.economy.resources.repository(ResourceRepository.class);
        loader = new PlaceCatalogLoader(c.galaxies.repository(GalaxyTemplateRepository.class),
                c.sectors.repository(SectorTypeRepository.class), c.stars.repository(StarTypeRepository.class),
                c.planets.repository(PlanetTypeRepository.class), c.sizes.repository(PlanetSizeRepository.class),
                c.districts.repository(DistrictKindRepository.class), c.traits.repository(TraitTypeRepository.class),
                c.richness.repository(RichnessLevelRepository.class),
                c.economy.families.repository(ResourceFamilyRepository.class), resources,
                c.weights.repository(PlaceWeightRepository.class));
        frames = new DomainFrameService(games.repository(GameRepository.class),
                f.players.repository(GamePlayerRepository.class), f.empires.repository(EmpireRepository.class),
                accounts.repository(PlayerAccountRepository.class), members.repository(AllianceMemberRepository.class),
                f.colonies.repository(ColonyRepository.class), f.warehouse, resources,
                fleets.repository(MapFleetRepository.class), f.galaxies.repository(GalaxyRepository.class),
                f.sectors.repository(SectorRepository.class));
        colonies = new ColoniesViewService(frames, f.colonies.repository(ColonyRepository.class),
                f.buildings.repository(ColonyBuildingRepository.class),
                f.constructions.repository(ColonyConstructionRepository.class), f.warehouse, f.economy, loader);
        ControlStep control = new ControlStep(f.galaxies.repository(GalaxyRepository.class),
                f.sectors.repository(SectorRepository.class), f.systems.repository(StarSystemRepository.class),
                f.colonies.repository(ColonyRepository.class), f.buildings.repository(ColonyBuildingRepository.class),
                f.systemBases.repository(SystemBaseRepository.class), fleets.repository(MapFleetRepository.class),
                new MemoryTable<MapFleetShip>("fe_map_fleet_ship", 1).repository(MapFleetShipRepository.class),
                new MemoryTable<ShipClass>("fe_ship_class", 1).repository(FleetShipClassRepository.class),
                f.players.repository(GamePlayerRepository.class), f.log);
        MapControl owners = (gameId, userId) -> new MapControl.Owners(
                userId == ANA ? ana.getOwner().getId() : berto.getOwner().getId(),
                Map.of(ana.getOwner().getId(), "Ana", berto.getOwner().getId(), "Berto"));
        domains = new DomainViewService(frames, f.colonies.repository(ColonyRepository.class),
                f.galaxies.repository(GalaxyRepository.class), f.systems.repository(StarSystemRepository.class),
                f.planets.repository(PlanetRepository.class), f.lanes.repository(HyperlaneRepository.class), loader,
                (gameId, userId) -> seen, owners, control);
        FactionCatalogBaseline.seed(factions.repository(FactionRepository.class));
        StartViewService starts = new StartViewService(games.repository(GameRepository.class),
                f.players.repository(GamePlayerRepository.class), f.empires.repository(EmpireRepository.class),
                f.founding);
        maps = new GalaxyMapService(f.galaxies.repository(GalaxyRepository.class),
                f.sectors.repository(SectorRepository.class), f.systems.repository(StarSystemRepository.class),
                f.lanes.repository(HyperlaneRepository.class), f.colonies.repository(ColonyRepository.class),
                factions.repository(FactionRepository.class), encounters.repository(EncounterRepository.class),
                logistics.repository(LogisticsOrderRepository.class), resources, loader, (gameId, userId) -> seen,
                owners, (gameId, userId) -> markers, frames, starts);
        SiegeViewService sieges = new SiegeViewService(games.repository(GameRepository.class),
                f.players.repository(GamePlayerRepository.class), fleets.repository(MapFleetRepository.class),
                f.colonies.repository(ColonyRepository.class), f.empires.repository(EmpireRepository.class),
                (gameId, now) -> relations);
        summaries = new SummaryViewService(frames, f.colonies.repository(ColonyRepository.class),
                fleets.repository(MapFleetRepository.class), fleetShips.repository(MapFleetShipRepository.class),
                encounters.repository(EncounterRepository.class), logistics.repository(LogisticsOrderRepository.class),
                resources, f.galaxies.repository(GalaxyRepository.class),
                f.systems.repository(StarSystemRepository.class), f.lanes.repository(HyperlaneRepository.class), owners,
                (gameId, now) -> relations, new ColonyDefenses(f.colonies.repository(ColonyRepository.class),
                        f.buildings.repository(ColonyBuildingRepository.class),
                        f.types.repository(ConstructionTypeRepository.class)), sieges);
        GalaxyViewService details = new GalaxyViewService(f.systems.repository(StarSystemRepository.class),
                f.planets.repository(PlanetRepository.class), f.districts.repository(PlanetDistrictRepository.class),
                f.sources.repository(DistrictSourceRepository.class),
                new MemoryTable<PlanetTrait>("fe_planet_trait", 1).repository(PlanetTraitRepository.class), loader,
                (gameId, userId) -> seen);
        systems = new SystemViewService(frames, f.systems.repository(StarSystemRepository.class),
                f.planets.repository(PlanetRepository.class), f.lanes.repository(HyperlaneRepository.class),
                f.colonies.repository(ColonyRepository.class), fleets.repository(MapFleetRepository.class),
                fleetShips.repository(MapFleetShipRepository.class), encounters.repository(EncounterRepository.class),
                f.systemBases.repository(SystemBaseRepository.class), new ColonyDefenses(
                        f.colonies.repository(ColonyRepository.class),
                        f.buildings.repository(ColonyBuildingRepository.class),
                        f.types.repository(ConstructionTypeRepository.class)), loader, owners, details);
    }

    private void account(long id, String name) {
        PlayerAccount a = new PlayerAccount();
        a.setId(id);
        a.setUsername(name);
        accounts.repository(PlayerAccountRepository.class).save(a);
    }
}
