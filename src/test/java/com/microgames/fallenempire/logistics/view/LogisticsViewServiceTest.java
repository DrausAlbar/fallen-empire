package com.microgames.fallenempire.logistics.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.fleet.FleetOrders;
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
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.HyperlaneRepository;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Logística de una colonia: las órdenes que salen de su almacén o llegan a él, con sus lunas. */
class LogisticsViewServiceTest {

    private final ColonyFixture f = new ColonyFixture(2);
    private final MemoryTable<LogisticsOrder> orders = new MemoryTable<>("fe_logistics_order", 1);
    private final Colony home = f.homeColony(100);
    private final Colony second = colony(false, null, 0, "Segunda");
    private final Colony third = colony(false, null, 1, "Tercera");
    private final Colony moon = colony(true, home, 0, "Luna");

    private Colony colony(boolean moon, Colony parent, int skip, String name) {
        List<Planet> free = f.planets.rows().stream().filter(p -> p.isMoon() == moon && !p.isHome()).toList();
        return f.colonies.repository(ColonyRepository.class)
                .save(new Colony(f.game, home.getOwner(), free.get(skip), parent, name, 0));
    }

    private LogisticsOrder order(Colony from, Colony to) {
        return new LogisticsOrder(f.game, home.getOwner(), from, to, "RES002", 10, 0, 1, null);
    }

    @Test
    void theOrdersThatLeaveOrReachTheColony() {
        assertTrue(LogisticsViewService.touches(order(home, second), home));
        assertTrue(LogisticsViewService.touches(order(second, home), home));
        assertFalse(LogisticsViewService.touches(order(second, third), home));
    }

    @Test
    void thePageOfAColonyHasOnlyItsOrdersAndStartsTheNewOneThere() {
        LogisticsOrderRepository repo = orders.repository(LogisticsOrderRepository.class);
        LogisticsOrder mine = repo.save(order(home, second));
        repo.save(order(home, third));
        LogisticsViewService views = service();
        LogisticsViewService.Page all = views.page(ColonyFixture.GAME_ID, 100).orElseThrow();
        assertNull(all.colony());
        assertEquals(2, all.orders().size());
        assertEquals(id(home), all.origin());
        assertEquals(id(second), all.destination());

        LogisticsViewService.Page page = views.page(ColonyFixture.GAME_ID, 100, second.getId()).orElseThrow();
        assertEquals("Segunda", page.colony().label());
        assertEquals(List.of(mine.getId()), page.orders().stream().map(LogisticsViewService.OrderRow::id).toList());
        assertEquals(id(second), page.origin());
        assertEquals(id(home), page.destination(), "otra colonia");
        assertTrue(views.page(ColonyFixture.GAME_ID, 200, second.getId()).isEmpty(), "de otro jugador");
    }

    private static String id(Colony c) {
        return String.valueOf(c.getId());
    }

    private LogisticsViewService service() {
        MemoryTable<Game> games = new MemoryTable<>("fe_game", 1);
        games.repository(GameRepository.class).save(f.game);
        MapFleetRepository fleets = new MemoryTable<MapFleet>("fe_map_fleet", 1).repository(MapFleetRepository.class);
        FleetOrders fleetOrders = new FleetOrders(fleets,
                new MemoryTable<MapFleetShip>("fe_map_fleet_ship", 1).repository(MapFleetShipRepository.class),
                new MemoryTable<ShipClass>("fe_ship_class", 1).repository(FleetShipClassRepository.class),
                f.galaxies.repository(GalaxyRepository.class), f.systems.repository(StarSystemRepository.class),
                f.lanes.repository(HyperlaneRepository.class), f.queue, f.log);
        return new LogisticsViewService(games.repository(GameRepository.class),
                f.players.repository(GamePlayerRepository.class), f.empires.repository(EmpireRepository.class),
                orders.repository(LogisticsOrderRepository.class), f.colonies.repository(ColonyRepository.class), fleets,
                fleetOrders, f.catalog.economy.resources.repository(ResourceRepository.class), f.warehouse,
                f.economy);
    }

    @Test
    void aMoonSharesTheStorageAndItsOrders() {
        assertTrue(LogisticsViewService.touches(order(moon, second), home));
        assertTrue(LogisticsViewService.touches(order(home, second), moon));
        assertEquals(home.getId(), moon.getParent().getId());
    }
}
