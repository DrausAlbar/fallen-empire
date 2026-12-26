package com.microgames.fallenempire.factions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.economy.ReferencePrices;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeOutputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.factions.catalog.Faction;
import com.microgames.fallenempire.factions.catalog.FactionRepository;
import com.microgames.fallenempire.factions.catalog.seed.FactionCatalogBaseline;
import com.microgames.fallenempire.factions.rules.MarketRules;
import com.microgames.fallenempire.fleet.FleetOrders;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.fleet.MapFleetShip;
import com.microgames.fallenempire.fleet.MapFleetShipRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.HyperlaneRepository;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.map.catalog.SectorRole;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Estaciones de las facciones en el mapa y compraventa con la bodega de una flota (pasos 8.1–8.2). */
class TradeOrdersTest {

    private final ColonyFixture f = new ColonyFixture(2);
    private final MemoryTable<Game> gameTable = new MemoryTable<>("fe_game", 1);
    private final MemoryTable<Faction> factions = new MemoryTable<>("fe_faction", 1);
    private final MemoryTable<MapFleet> fleets = new MemoryTable<>("fe_map_fleet", 1);
    private final MemoryTable<MapFleetShip> ships = new MemoryTable<>("fe_map_fleet_ship", 1);
    private final MemoryTable<ShipClass> classes = new MemoryTable<>("fe_ship_class", 1);
    private final FleetOrders fleetOrders = new FleetOrders(fleets.repository(MapFleetRepository.class),
            ships.repository(MapFleetShipRepository.class), classes.repository(FleetShipClassRepository.class),
            f.galaxies.repository(GalaxyRepository.class), f.systems.repository(StarSystemRepository.class),
            f.lanes.repository(HyperlaneRepository.class), f.queue, f.log);
    private final Markets markets;
    private final TradeOrders trade;
    private final Colony a = f.homeColony(100);
    private final Colony b = f.homeColony(200);

    TradeOrdersTest() {
        FactionCatalogBaseline.seed(factions.repository(FactionRepository.class));
        gameTable.repository(GameRepository.class).save(f.game);
        ShipClass hauler = new ShipClass();
        ReflectionTestUtils.setField(hauler, "id", 1L);
        hauler.setCode("HAULER");
        hauler.setName("Carguero");
        hauler.setHull(100);
        hauler.setSignature(100);
        hauler.setSpeed(100);
        hauler.setSize(ShipSize.MEDIUM);
        hauler.setValue(100);
        hauler.setCargoCapacity(1000);
        classes.repository(FleetShipClassRepository.class).save(hauler);
        ReferencePrices prices = new ReferencePrices(f.catalog.economy.resources.repository(ResourceRepository.class),
                f.catalog.economy.recipes.repository(RecipeRepository.class),
                f.catalog.economy.inputs.repository(RecipeInputRepository.class),
                f.catalog.economy.outputs.repository(RecipeOutputRepository.class));
        markets = new Markets(f.galaxies.repository(GalaxyRepository.class),
                f.systems.repository(StarSystemRepository.class), factions.repository(FactionRepository.class),
                f.catalog.economy.resources.repository(ResourceRepository.class), prices);
        trade = new TradeOrders(gameTable.repository(GameRepository.class),
                f.players.repository(GamePlayerRepository.class), fleets.repository(MapFleetRepository.class),
                fleetOrders, f.empires.repository(EmpireRepository.class), markets, f.log);
    }

    private Markets.Station station(SectorRole role) {
        return markets.stations(f.game.getId()).values().stream().filter(s -> s.faction().role() == role)
                .findFirst().orElseThrow();
    }

    private MapFleet haulerAt(long systemId) {
        StarSystem s = f.systems.rows().stream().filter(x -> x.getId() == systemId).findFirst().orElseThrow();
        return fleetOrders.create(f.game, a.getOwner(), s, "Cargueros", Map.of("HAULER", 1));
    }

    private Empire empire() {
        return f.empires.repository(EmpireRepository.class).findByPlayerId(a.getOwner().getId()).orElseThrow();
    }

    @Test
    void theCoreAndEachFactionZoneHaveOneStation() {
        Map<Long, Markets.Station> stations = markets.stations(f.game.getId());
        assertEquals(4, stations.size());
        assertEquals(List.of("FAC01", "FAC02", "FAC03", "FAC04"),
                stations.values().stream().map(s -> s.faction().getCode()).sorted().toList());
        for (Markets.Station st : stations.values()) {
            StarSystem s = f.systems.rows().stream().filter(x -> x.getId() == st.systemId()).findFirst().orElseThrow();
            assertEquals(st.faction().role(), s.getSector().getRole());
            long mine = d2(s);
            assertTrue(f.systems.rows().stream().filter(x -> x.getSector().getId().equals(s.getSector().getId()))
                    .allMatch(x -> d2(x) >= mine), "la estación es el sistema más cercano al centro del sector");
        }
    }

    private static long d2(StarSystem s) {
        long dx = s.getX() - s.getSector().getX();
        long dy = s.getY() - s.getSector().getY();
        return dx * dx + dy * dy;
    }

    @Test
    void theEmpireTradesT1ToT4AndTheFactionsOnlyT1AndT2() {
        List<Markets.Quote> core = markets.quotes(station(SectorRole.IMPERIAL_CORE).faction());
        List<Markets.Quote> zone = markets.quotes(station(SectorRole.FACTION_ZONE).faction());
        assertTrue(core.stream().anyMatch(q -> q.tier().equals("T4")));
        assertTrue(core.stream().noneMatch(q -> q.tier().equals("T0")), "ni el agua ni la energía");
        assertTrue(zone.stream().allMatch(q -> q.tier().equals("T1") || q.tier().equals("T2")));
        assertFalse(zone.isEmpty());
        Markets.Quote q = zone.get(0);
        assertEquals(q.reference() * 1.13, q.buy(), 1e-9);
        assertEquals(q.reference() * 0.87, q.sell(), 1e-9);
    }

    @Test
    void buyingFillsTheHoldAndSellingPaysBack() {
        Markets.Station st = station(SectorRole.FACTION_ZONE);
        Markets.Quote q = markets.quotes(st.faction()).get(0);
        MapFleet fleet = haulerAt(st.systemId());
        empire().setCredits(1_000_000);
        assertEquals(List.of(), trade.buy(f.game.getId(), 100, fleet.getId(), q.code(), 100));
        assertEquals(q.code(), fleet.getCargoResource());
        assertEquals(100, fleet.getCargoAmount(), 1e-9);
        long paid = MarketRules.cost(100, q.buy());
        assertEquals(1_000_000 - paid, empire().getCredits());
        assertEquals(List.of(MarketRules.NO_SPACE), trade.buy(f.game.getId(), 100, fleet.getId(), q.code(), 901));
        assertEquals(List.of(), trade.sell(f.game.getId(), 100, fleet.getId(), 100));
        assertNull(fleet.getCargoResource());
        assertEquals(1_000_000 - paid + MarketRules.revenue(100, q.sell()), empire().getCredits());
        assertTrue(f.logs.rows().stream().anyMatch(l -> l.getTitle().startsWith("Compra en")));
        assertTrue(f.logs.rows().stream().anyMatch(l -> l.getTitle().startsWith("Venta en")));
    }

    @Test
    void onlyAtAStationAndOnlyWhatItTrades() {
        MapFleet home = haulerAt(a.getPlanet().getSystem().getId());
        empire().setCredits(1_000_000);
        Markets.Station zone = station(SectorRole.FACTION_ZONE);
        String t1 = markets.quotes(zone.faction()).get(0).code();
        assertEquals(List.of(MarketRules.NO_MARKET), trade.buy(f.game.getId(), 100, home.getId(), t1, 1));
        String t4 = markets.quotes(station(SectorRole.IMPERIAL_CORE).faction()).stream()
                .filter(q -> q.tier().equals("T4")).findFirst().orElseThrow().code();
        MapFleet there = haulerAt(zone.systemId());
        assertEquals(List.of(MarketRules.NOT_TRADED), trade.buy(f.game.getId(), 100, there.getId(), t4, 1));
        assertEquals(List.of(TradeOrders.NO_FLEET), trade.buy(f.game.getId(), 200, there.getId(), t1, 1));
        empire().setCredits(0);
        assertEquals(List.of(MarketRules.NO_CREDITS), trade.buy(f.game.getId(), 100, there.getId(), t1, 1));
    }
}