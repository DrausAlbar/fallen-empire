package com.microgames.fallenempire.fleet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyBuilding;
import com.microgames.fallenempire.colony.ColonyBuildingRepository;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.fleet.catalog.ShipCost;
import com.microgames.fallenempire.fleet.catalog.ShipCostRepository;
import com.microgames.fallenempire.fleet.rules.ShipRecipes;
import com.microgames.fallenempire.fleet.rules.ShipyardRules;
import com.microgames.fallenempire.game.engine.GameEvent;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.HyperlaneRepository;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Astilleros y mantenimiento: encargar pagando por adelantado, una nave por evento, cancelar y pagar por pulso. */
class ShipyardOrdersTest {

    private final ColonyFixture f = new ColonyFixture(2);
    private final MemoryTable<MapFleet> fleets = new MemoryTable<>("fe_map_fleet", 1);
    private final MemoryTable<MapFleetShip> ships = new MemoryTable<>("fe_map_fleet_ship", 1);
    private final MemoryTable<ShipClass> classes = new MemoryTable<>("fe_ship_class", 1);
    private final MemoryTable<ShipCost> costTable = new MemoryTable<>("fe_ship_cost", 1);
    private final MemoryTable<ShipOrder> orderTable = new MemoryTable<>("fe_ship_order", 1);
    private final ShipCosts costs = new ShipCosts(costTable.repository(ShipCostRepository.class),
            classes.repository(FleetShipClassRepository.class));
    private final ShipyardOrders shipyards;
    private final ShipBuiltHandler handler;
    private final FleetUpkeepStep upkeep;
    private final Colony home = f.homeColony(100);
    private final Empire empire = f.empires.rows().get(0);

    ShipyardOrdersTest() {
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", 1L);
        c.setCode(ShipRecipes.LIGHT_HAULER);
        c.setName("Corbeta");
        c.setSpeed(100);
        classes.repository(FleetShipClassRepository.class).save(c);
        costTable.repository(ShipCostRepository.class).save(new ShipCost(ShipRecipes.LIGHT_HAULER, 7200, 100, 0.4, "RES031=5"));
        FleetOrders fleetOrders = new FleetOrders(fleets.repository(MapFleetRepository.class),
                ships.repository(MapFleetShipRepository.class), classes.repository(FleetShipClassRepository.class),
                f.galaxies.repository(GalaxyRepository.class), f.systems.repository(StarSystemRepository.class),
                f.lanes.repository(HyperlaneRepository.class), f.queue, f.log);
        shipyards = new ShipyardOrders(orderTable.repository(ShipOrderRepository.class), costs,
                classes.repository(FleetShipClassRepository.class), f.buildings.repository(ColonyBuildingRepository.class),
                f.types.repository(ConstructionTypeRepository.class), f.warehouse, f.empires.repository(
                        com.microgames.fallenempire.colony.EmpireRepository.class), fleetOrders, f.queue, f.log,
                f.catalog.economy.resources.repository(ResourceRepository.class));
        handler = new ShipBuiltHandler(orderTable.repository(ShipOrderRepository.class), shipyards);
        upkeep = new FleetUpkeepStep(fleets.repository(MapFleetRepository.class),
                ships.repository(MapFleetShipRepository.class), costs,
                f.empires.repository(com.microgames.fallenempire.colony.EmpireRepository.class), f.log);
    }

    private void buildShipyard(int level) {
        String code = f.types.rows().stream().filter(t -> t.getKind() == ConstructionKind.SHIPYARD).findFirst()
                .orElseThrow().getCode();
        f.buildings.repository(ColonyBuildingRepository.class).save(new ColonyBuilding(home, 0, 1, code, level));
    }

    private GameEvent lastEvent() {
        return f.events.rows().get(f.events.rows().size() - 1);
    }

    @Test
    void withoutShipyardNothingIsOrdered() {
        assertEquals(List.of("Esta colonia no tiene astillero."),
                shipyards.order(f.game, home.getOwner(), home, ShipRecipes.LIGHT_HAULER, 1, 0));
    }

    @Test
    void aClassThatIsNotOfferedCannotBeOrdered() {
        buildShipyard(1);
        ShipClass cruiser = new ShipClass();
        cruiser.setCode("CRUISER");
        cruiser.setSpeed(55);
        classes.repository(FleetShipClassRepository.class).save(cruiser);
        assertEquals(List.of(ShipyardRules.NOT_OFFERED),
                shipyards.order(f.game, home.getOwner(), home, "CRUISER", 1, 0));
    }

    @Test
    void anOrderPaysUpFrontAndDeliversOneShipPerEvent() {
        buildShipyard(2);
        f.put(home, "RES031", 12);
        long credits = empire.getCredits();
        assertEquals(List.of(), shipyards.order(f.game, home.getOwner(), home, ShipRecipes.LIGHT_HAULER, 2, 0));
        assertEquals(credits - 200, empire.getCredits());
        assertEquals(2, f.warehouse.amount(home, "RES031"), 1e-9);
        ShipOrder o = orderTable.rows().get(0);
        assertEquals(3600, o.getEndsAtGameSeconds(), "7200 s / nivel 2");

        handler.handle(f.game, lastEvent());
        assertEquals(1, o.getRemaining());
        assertEquals(1, fleets.rows().size());
        assertEquals("Flota de " + home.getName(), fleets.rows().get(0).getName());
        assertEquals(7200, o.getEndsAtGameSeconds(), "la siguiente nave empieza al acabar la anterior");

        handler.handle(f.game, lastEvent());
        assertTrue(orderTable.rows().isEmpty());
        assertEquals(1, fleets.rows().size(), "se suman a la misma flota");
        assertEquals(2, ships.rows().get(0).getCount());
    }

    @Test
    void notEnoughGoodsOrCreditsRefuses() {
        buildShipyard(1);
        f.put(home, "RES031", 4);
        List<String> errors = shipyards.order(f.game, home.getOwner(), home, ShipRecipes.LIGHT_HAULER, 1, 0);
        assertEquals(1, errors.size());
        assertTrue(errors.get(0).startsWith("Faltan mercancías"), errors.toString());
        assertTrue(orderTable.rows().isEmpty());
        assertFalse(shipyards.order(f.game, home.getOwner(), home, ShipRecipes.LIGHT_HAULER, ShipyardRules.MAX_QUANTITY + 1, 0)
                .isEmpty());
    }

    @Test
    void cancellingRefundsTheShipsStillMissing() {
        buildShipyard(1);
        f.put(home, "RES031", 15);
        long credits = empire.getCredits();
        shipyards.order(f.game, home.getOwner(), home, ShipRecipes.LIGHT_HAULER, 3, 0);
        handler.handle(f.game, lastEvent());
        shipyards.cancel(f.game, home.getOwner(), orderTable.rows().get(0), 7300);
        assertEquals(credits - 100, empire.getCredits());
        assertEquals(10, f.warehouse.amount(home, "RES031"), 1e-9);
        GameEvent stale = lastEvent();
        handler.handle(f.game, stale);
        assertEquals(1, ships.rows().get(0).getCount(), "el evento de un pedido cancelado no hace nada");
    }

    @Test
    void upkeepIsPaidEveryPulseWithFractions() {
        buildShipyard(1);
        f.put(home, "RES031", 25);
        shipyards.order(f.game, home.getOwner(), home, ShipRecipes.LIGHT_HAULER, 5, 0);
        for (int i = 0; i < 5; i++) {
            handler.handle(f.game, lastEvent());
        }
        long credits = empire.getCredits();
        PulseContext pulse = new PulseContext(f.game, 1, 600, new Random(1));
        upkeep.run(pulse);
        assertEquals(credits - 2, empire.getCredits(), "5 × 0,4");
        empire.setCredits(1);
        upkeep.run(pulse);
        assertEquals(-1, empire.getCredits());
        assertTrue(f.logs.rows().stream().anyMatch(l -> l.getTitle().equals("Créditos en negativo")));
    }

    @Test
    void fractionsAccumulate() {
        empire.setCredits(0);
        for (int i = 0; i < 10; i++) {
            empire.addCredits(0.15);
        }
        assertEquals(1, empire.getCredits());
        assertEquals(0.5, empire.getCreditFraction(), 1e-9);
    }
}