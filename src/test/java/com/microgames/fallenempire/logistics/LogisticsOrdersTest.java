package com.microgames.fallenempire.logistics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.fleet.FleetArrivalHandler;
import com.microgames.fallenempire.fleet.FleetOrders;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.fleet.MapFleetShip;
import com.microgames.fallenempire.fleet.MapFleetShipRepository;
import com.microgames.fallenempire.fleet.rules.FleetStance;
import com.microgames.fallenempire.game.engine.GameEvent;
import com.microgames.fallenempire.logistics.rules.LogisticsProblem;
import com.microgames.fallenempire.logistics.rules.LogisticsRules;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.HyperlaneRepository;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Órdenes logísticas: crear con una flota de carga, viajes de ida y vuelta por cupo de ciclo, motivos y borrar. */
class LogisticsOrdersTest {

    private static final String GOOD = "RES002";

    private final ColonyFixture f = new ColonyFixture(2);
    private final MemoryTable<MapFleet> fleets = new MemoryTable<>("fe_map_fleet", 1);
    private final MemoryTable<MapFleetShip> ships = new MemoryTable<>("fe_map_fleet_ship", 1);
    private final MemoryTable<ShipClass> classes = new MemoryTable<>("fe_ship_class", 1);
    private final MemoryTable<LogisticsOrder> orderTable = new MemoryTable<>("fe_logistics_order", 1);
    private final FleetOrders fleetOrders;
    private final FleetArrivalHandler arrivals;
    private final LogisticsOrders logistics;
    private final Colony home = f.homeColony(100);
    private final Colony second;

    LogisticsOrdersTest() {
        shipClass(1, "HAULER", 500);
        shipClass(2, "FIGHTER", 0);
        fleetOrders = new FleetOrders(fleets.repository(MapFleetRepository.class),
                ships.repository(MapFleetShipRepository.class), classes.repository(FleetShipClassRepository.class),
                f.galaxies.repository(GalaxyRepository.class), f.systems.repository(StarSystemRepository.class),
                f.lanes.repository(HyperlaneRepository.class), f.queue, f.log);
        arrivals = new FleetArrivalHandler(fleets.repository(MapFleetRepository.class), fleetOrders);
        logistics = new LogisticsOrders(orderTable.repository(LogisticsOrderRepository.class),
                f.colonies.repository(ColonyRepository.class), fleets.repository(MapFleetRepository.class),
                fleetOrders, f.warehouse, f.catalog.economy.resources.repository(ResourceRepository.class));
        Planet other = f.planets.rows().stream()
                .filter(p -> p.getParent() == null && !p.getSystem().getId().equals(home.getPlanet().getSystem().getId())
                        && p.getSystem().getSector().getId().equals(home.getPlanet().getSystem().getSector().getId()))
                .findFirst().orElseThrow();
        second = f.colonies.repository(ColonyRepository.class)
                .save(new Colony(f.game, home.getOwner(), other, null, "Segunda", 0));
    }

    private void shipClass(long id, String code, int cargo) {
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", id);
        c.setCode(code);
        c.setName(code);
        c.setSpeed(100);
        c.setCargoCapacity(cargo);
        classes.repository(FleetShipClassRepository.class).save(c);
    }

    private MapFleet fleet(String code) {
        return fleetOrders.create(f.game, home.getOwner(), home.getPlanet().getSystem(), code, Map.of(code, 1));
    }

    private List<String> create(MapFleet fleet, double perCycle, double keep) {
        return create(fleet, perCycle, keep, 0);
    }

    private List<String> create(MapFleet fleet, double perCycle, double keep, int assign) {
        return logistics.create(f.game, home.getOwner(), new LogisticsOrders.Form(home.getId(), second.getId(), GOOD,
                perCycle, keep, 3, fleet.getId(), assign));
    }

    @Test
    void theDestinationNeedsSpaceForTheGoodsAndItCanBeAssignedWithTheOrder() {
        MapFleet hauler = fleet("HAULER");
        String problem = create(hauler, 100, 0).get(0);
        assertTrue(problem.contains("no tiene sitio en el almacén de Segunda"), problem);
        assertFalse(hauler.busy());
        assertTrue(create(hauler, 100, 0, 7).get(0).contains("elige una"), "solo las cantidades de la lista");
        assertTrue(create(hauler, 100, 0, 500).get(0).contains("solo tiene 0"), "aún no tiene almacenes");
        f.government(second, 1);
        assertEquals(List.of(), create(hauler, 100, 0, 500));
        assertEquals(500, f.warehouse.open(second).ledger().limit(GOOD));
        assertTrue(hauler.busy());
    }

    /** Lleva la flota hasta el final de su viaje; devuelve el segundo de llegada. */
    private long arrive(MapFleet fleet) {
        long at = 0;
        while (fleet.moving()) {
            at = fleet.getLegEndAtGameSeconds();
            final long end = at;
            GameEvent e = f.events.rows().stream()
                    .filter(x -> x.getType().equals(FleetOrders.ARRIVAL_EVENT) && fleet.getId().equals(x.getRefId())
                            && x.getAtGameSeconds() == end)
                    .reduce((a, b) -> b).orElseThrow();
            arrivals.handle(f.game, e);
        }
        return at;
    }

    @Test
    void creatingNeedsAFleetWithCargoShips() {
        f.put(second, GOOD, 0); // sitio en el destino
        assertEquals(List.of("Esa flota no lleva naves de carga."), create(fleet("FIGHTER"), 100, 0));
        MapFleet hauler = fleet("HAULER");
        assertEquals(List.of(), create(hauler, 100, 0));
        assertTrue(hauler.busy());
        assertEquals(FleetStance.AVOID, hauler.getStance());
        assertEquals(List.of("Esa flota ya cumple otra orden."), create(hauler, 100, 0));
    }

    @Test
    void theFleetShuttlesUntilTheCycleQuotaIsMet() {
        f.put(second, GOOD, 0); // sitio en el destino
        f.put(home, GOOD, 1000);
        MapFleet hauler = fleet("HAULER");
        create(hauler, 700, 100);
        LogisticsOrder o = orderTable.rows().get(0);

        logistics.pulse(f.game, 0);
        assertEquals(LogisticsProblem.TRAVELLING, o.getStatus());
        assertEquals(500, hauler.getCargoAmount(), 1e-9);
        assertEquals(500, f.warehouse.amount(home, GOOD), 1e-9);

        long t = arrive(hauler);
        logistics.pulse(f.game, t);
        assertEquals(500, o.getDelivered(), 1e-9);
        assertEquals(500, f.warehouse.amount(second, GOOD), 1e-9);
        assertFalse(hauler.loaded());

        t = arrive(hauler);
        logistics.pulse(f.game, t);
        assertEquals(200, hauler.getCargoAmount(), 1e-9, "solo lo que falta del cupo");
        t = arrive(hauler);
        logistics.pulse(f.game, t);
        assertEquals(700, o.getDelivered(), 1e-9);
        t = arrive(hauler);
        logistics.pulse(f.game, t);
        assertEquals(LogisticsProblem.DONE, o.getStatus());
        assertEquals(100, LogisticsRules.fulfillment(o.getDelivered(), o.getPerCycle()) * 100, 1e-9);

        long nextCycle = ImperialCalendar.CYCLE_SECONDS;
        logistics.pulse(f.game, nextCycle);
        assertEquals(0, o.getDelivered(), 1e-9, "el cupo vuelve a 0 en cada ciclo");
        assertEquals(200, hauler.getCargoAmount(), 1e-9, "carga lo que queda por encima del mínimo (300 - 100)");
    }

    @Test
    void withoutGoodsItSaysWhy() {
        f.put(second, GOOD, 0); // sitio en el destino
        f.put(home, GOOD, 50);
        MapFleet hauler = fleet("HAULER");
        create(hauler, 700, 100);
        logistics.pulse(f.game, 0);
        assertEquals(LogisticsProblem.NO_GOODS, orderTable.rows().get(0).getStatus());
        assertTrue(LogisticsProblem.NO_GOODS.isFailing());
        assertFalse(hauler.moving());
    }

    @Test
    void anEngagedFleetIsNotMoved() {
        f.put(second, GOOD, 0); // sitio en el destino
        f.put(home, GOOD, 1000);
        MapFleet hauler = fleet("HAULER");
        create(hauler, 700, 0);
        hauler.setEngaged(true);
        logistics.pulse(f.game, 0);
        assertEquals(LogisticsProblem.ENGAGED, orderTable.rows().get(0).getStatus());
        assertFalse(hauler.moving());
    }

    @Test
    void aBlockadedOriginLoadsNothing() {
        f.put(second, GOOD, 0); // sitio en el destino
        f.put(home, GOOD, 1000);
        MapFleet hauler = fleet("HAULER");
        create(hauler, 700, 0);
        home.setBlockaded(true);
        logistics.pulse(f.game, 0);
        assertEquals(LogisticsProblem.BLOCKADED, orderTable.rows().get(0).getStatus());
        assertFalse(hauler.loaded());
        assertFalse(hauler.moving());
    }
    @Test
    void deletingFreesTheFleetAndUnloadsAtAnOwnColony() {
        f.put(second, GOOD, 0);
        f.put(home, GOOD, 1000);
        MapFleet hauler = fleet("HAULER");
        create(hauler, 700, 0);
        logistics.pulse(f.game, 0);
        arrive(hauler);
        assertTrue(hauler.loaded());
        assertEquals(List.of(), logistics.delete(home.getOwner(), orderTable.rows().get(0)));
        assertFalse(hauler.busy());
        assertFalse(hauler.loaded());
        assertNull(hauler.getCargoResource());
        assertEquals(500, f.warehouse.amount(second, GOOD), 1e-9);
        assertTrue(orderTable.rows().isEmpty());
    }

    @Test
    void theLoadRespectsCapacityQuotaAndMinimum() {
        assertEquals(500, LogisticsRules.load(500, 1000, 0, 2000, 100), 1e-9);
        assertEquals(300, LogisticsRules.load(500, 1000, 700, 2000, 100), 1e-9);
        assertEquals(50, LogisticsRules.load(500, 1000, 0, 150, 100), 1e-9);
        assertEquals(0, LogisticsRules.load(500, 1000, 0, 80, 100), 1e-9);
    }

    @Test
    void theStorageOfTheDestinationExpectsWhatItsOrdersBring() {
        LogisticsOrderRepository repo = orderTable.repository(LogisticsOrderRepository.class);
        LogisticsIncoming incoming = new LogisticsIncoming(repo);
        LogisticsOrder o = repo.save(new LogisticsOrder(f.game, home.getOwner(), home, second, GOOD, 10, 0, 1, null));
        assertEquals(Set.of(GOOD), incoming.incoming(second));
        assertEquals(Set.of(), incoming.incoming(home), "de aquí sale");
        o.setPaused(true);
        assertEquals(Set.of(), incoming.incoming(second), "en pausa no trae nada");
    }
}
