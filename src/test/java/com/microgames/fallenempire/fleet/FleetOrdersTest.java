package com.microgames.fallenempire.fleet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.fleet.rules.FleetStance;
import com.microgames.fallenempire.fleet.rules.InitialFleet;
import com.microgames.fallenempire.fleet.rules.Routes;
import com.microgames.fallenempire.game.engine.GameEvent;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.HyperlaneRepository;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Flotas del mapa: flota inicial, viaje por tramos con eventos, detener, dividir, unir y postura. */
class FleetOrdersTest {

    private final ColonyFixture f = new ColonyFixture(2);
    private final MemoryTable<MapFleet> fleets = new MemoryTable<>("fe_map_fleet", 1);
    private final MemoryTable<MapFleetShip> ships = new MemoryTable<>("fe_map_fleet_ship", 1);
    private final MemoryTable<ShipClass> classes = new MemoryTable<>("fe_ship_class", 1);
    private final FleetOrders orders;
    private final FleetArrivalHandler handler;
    private final Colony home = f.homeColony(100);
    private final GamePlayer me = home.getOwner();
    private final StarSystem homeSystem = home.getPlanet().getSystem();

    FleetOrdersTest() {
        shipClass("LIGHT_FIGHTER", 158);
        shipClass("DESTROYER", 77);
        shipClass("CRUISER", 55);
        orders = new FleetOrders(fleets.repository(MapFleetRepository.class),
                ships.repository(MapFleetShipRepository.class), classes.repository(FleetShipClassRepository.class),
                f.galaxies.repository(GalaxyRepository.class), f.systems.repository(StarSystemRepository.class),
                f.lanes.repository(HyperlaneRepository.class), f.queue, f.log);
        handler = new FleetArrivalHandler(fleets.repository(MapFleetRepository.class), orders);
    }

    private void shipClass(String code, int speed) {
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", (long) classes.rows().size() + 1);
        c.setCode(code);
        c.setName(code);
        c.setSpeed(speed);
        classes.repository(FleetShipClassRepository.class).save(c);
    }

    private MapFleet homeFleet() {
        new InitialFleetFounder(orders).founded(f.game, f.empires.rows().get(0), 0);
        return fleets.rows().get(0);
    }

    /** Un sistema a dos saltos o más del natal. */
    private long farSystem() {
        Map<Long, List<Routes.Edge>> graph = orders.graph(f.game);
        return f.systems.rows().stream().map(StarSystem::getId)
                .filter(id -> Routes.shortestPath(graph, homeSystem.getId(), id).size() >= 2)
                .findFirst().orElseThrow();
    }

    /** Ejecuta los eventos pendientes en orden, como el motor. */
    private void runEvents() {
        while (!f.events.rows().isEmpty()) {
            GameEvent e = f.events.rows().stream().min(Comparator.comparingLong(GameEvent::getAtGameSeconds)
                    .thenComparing(GameEvent::getId)).orElseThrow();
            f.events.delete(e);
            handler.handle(f.game, e);
        }
    }

    @Test
    void anEmpireStartsWithItsFleetAtHome() {
        MapFleet fleet = homeFleet();
        assertEquals(InitialFleet.NAME, fleet.getName());
        assertEquals(homeSystem, fleet.getSystem());
        assertEquals(Map.of("CRUISER", 1, "DESTROYER", 1, "LIGHT_FIGHTER", 2), orders.content(fleet));
        assertEquals(55, orders.speed(fleet));
        assertEquals(FleetStance.DEFAULT, fleet.getStance());
    }

    @Test
    void aFleetTravelsLegByLegAndStopsAtItsDestination() {
        MapFleet fleet = homeFleet();
        long target = farSystem();
        List<Long> path = Routes.shortestPath(orders.graph(f.game), homeSystem.getId(), target);
        assertEquals(List.of(), orders.move(f.game, me, fleet, target, 1000));
        assertTrue(fleet.moving());
        assertEquals(path.get(0), fleet.getNextSystem().getId());
        assertEquals(path.subList(1, path.size()), fleet.routeIds());
        assertEquals(1, f.events.rows().size());
        assertEquals(fleet.getLegEndAtGameSeconds(), f.events.rows().get(0).getAtGameSeconds());
        runEvents();
        assertFalse(fleet.moving());
        assertEquals(target, fleet.getSystem().getId());
        assertTrue(f.logs.rows().stream().anyMatch(l -> l.getTitle().contains("llega a")));
    }

    @Test
    void stoppingEndsTheTripAtTheNextSystem() {
        MapFleet fleet = homeFleet();
        long target = farSystem();
        orders.move(f.game, me, fleet, target, 0);
        long next = fleet.getNextSystem().getId();
        assertEquals(List.of(), orders.stop(me, fleet));
        runEvents();
        assertEquals(next, fleet.getSystem().getId());
        assertFalse(fleet.moving());
    }

    @Test
    void onlyItsOwnerMovesItAndNotWhereItAlreadyIs() {
        MapFleet fleet = homeFleet();
        GamePlayer other = f.join(200);
        assertEquals(List.of("No es tu flota."), orders.move(f.game, other, fleet, farSystem(), 0));
        assertEquals(List.of("La flota ya está en ese sistema."),
                orders.move(f.game, me, fleet, homeSystem.getId(), 0));
        assertEquals(List.of("Ese sistema no existe."), orders.move(f.game, me, fleet, 999_999, 0));
    }

    @Test
    void aFleetSplitsAndMergesBack() {
        MapFleet fleet = homeFleet();
        assertEquals(List.of(), orders.split(f.game, me, fleet, Map.of("LIGHT_FIGHTER", 2), "Exploradores"));
        MapFleet scouts = fleets.rows().get(1);
        assertEquals(Map.of("LIGHT_FIGHTER", 2), orders.content(scouts));
        assertEquals(Map.of("CRUISER", 1, "DESTROYER", 1), orders.content(fleet));
        assertEquals(158, orders.speed(scouts));
        assertEquals(List.of(), orders.merge(me, fleet, scouts));
        assertEquals(1, fleets.rows().size());
        assertEquals(Map.of("CRUISER", 1, "DESTROYER", 1, "LIGHT_FIGHTER", 2), orders.content(fleet));
    }

    @Test
    void aMovingFleetNeitherSplitsNorMerges() {
        MapFleet fleet = homeFleet();
        orders.split(f.game, me, fleet, Map.of("LIGHT_FIGHTER", 1), "B");
        MapFleet other = fleets.rows().get(1);
        orders.move(f.game, me, other, farSystem(), 0);
        assertEquals(List.of("Una flota en viaje no se divide."),
                orders.split(f.game, me, other, Map.of("LIGHT_FIGHTER", 1), "C"));
        assertEquals(List.of("Solo se unen flotas paradas en el mismo sistema."), orders.merge(me, fleet, other));
        assertEquals(List.of(), orders.stance(me, fleet, FleetStance.AVOID));
        assertEquals(FleetStance.AVOID, fleet.getStance());
    }
}
