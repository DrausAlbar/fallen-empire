package com.microgames.fallenempire.fleet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.fleet.rules.ColonizationRules;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.HyperlaneRepository;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.PlanetRepository;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Colonizar: la nave colonia se gasta en un planeta libre de su sistema y funda la colonia. */
class ColonizationTest {

    private final ColonyFixture f = new ColonyFixture(2);
    private final MemoryTable<MapFleet> fleets = new MemoryTable<>("fe_map_fleet", 1);
    private final MemoryTable<MapFleetShip> ships = new MemoryTable<>("fe_map_fleet_ship", 1);
    private final MemoryTable<ShipClass> classes = new MemoryTable<>("fe_ship_class", 1);
    private final FleetOrders orders = new FleetOrders(fleets.repository(MapFleetRepository.class),
            ships.repository(MapFleetShipRepository.class), classes.repository(FleetShipClassRepository.class),
            f.galaxies.repository(GalaxyRepository.class), f.systems.repository(StarSystemRepository.class),
            f.lanes.repository(HyperlaneRepository.class), f.queue, f.log);
    private final Colonization colonization = new Colonization(fleets.repository(MapFleetRepository.class),
            ships.repository(MapFleetShipRepository.class), f.planets.repository(PlanetRepository.class),
            f.colonies.repository(ColonyRepository.class), f.log, f.start, f.warehouse);
    private final Colony home = f.homeColony(100);

    ColonizationTest() {
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", 1L);
        c.setCode(ColonizationRules.COLONY_SHIP);
        c.setName("Nave colonia");
        c.setHull(100);
        c.setSignature(100);
        c.setSpeed(60);
        c.setSize(ShipSize.MEDIUM);
        c.setValue(100);
        classes.repository(FleetShipClassRepository.class).save(c);
    }

    private MapFleet colonyShips(int n) {
        return orders.create(f.game, home.getOwner(), home.getPlanet().getSystem(), "Colonos",
                Map.of(ColonizationRules.COLONY_SHIP, n));
    }

    @Test
    void theColonyShipFoundsAColonyAndIsSpent() {
        MapFleet fleet = colonyShips(2);
        List<Planet> targets = colonization.targets(fleet);
        assertFalse(targets.isEmpty(), "el sistema natal tiene planetas libres");
        assertTrue(targets.stream().noneMatch(p -> p.isMoon() || p.isHome()));
        Planet first = targets.get(0);
        assertEquals(List.of(), colonization.colonize(f.game, home.getOwner(), fleet, first.getId(), 500));
        Colony colony = f.colonies.repository(ColonyRepository.class).findByPlanetId(first.getId()).orElseThrow();
        assertEquals(home.getOwner().getId(), colony.getOwner().getId());
        assertEquals(ColonizationRules.settlers(first.isHabitable()), colony.getPopulation(), 1e-9);
        assertEquals(ColonizationRules.START_METAL, f.warehouse.amount(colony, "RES063"), 1e-9, "metal para empezar");
        assertEquals(1, orders.content(fleet).get(ColonizationRules.COLONY_SHIP));
        assertEquals(List.of(ColonizationRules.TAKEN),
                colonization.colonize(f.game, home.getOwner(), fleet, first.getId(), 600));
        if (targets.size() > 1) {
            assertEquals(List.of(), colonization.colonize(f.game, home.getOwner(), fleet, targets.get(1).getId(), 700));
            assertTrue(fleets.rows().isEmpty(), "sin naves, la flota desaparece");
        }
    }

    @Test
    void theHomePlanetAndOtherSystemsAreNotTargets() {
        MapFleet fleet = colonyShips(1);
        assertEquals(List.of(ColonizationRules.TAKEN),
                colonization.colonize(f.game, home.getOwner(), fleet, home.getPlanet().getId(), 0));
        Planet elsewhere = f.planets.rows().stream()
                .filter(p -> !p.getSystem().getId().equals(home.getPlanet().getSystem().getId())).findFirst()
                .orElseThrow();
        assertTrue(colonization.colonize(f.game, home.getOwner(), fleet, elsewhere.getId(), 0)
                .contains(ColonizationRules.NOT_HERE));
    }

    @Test
    void theRulesListEveryProblem() {
        assertEquals(List.of(ColonizationRules.MOVING, ColonizationRules.NO_SHIP, ColonizationRules.NOT_HERE),
                ColonizationRules.problems(true, false, false, false, false, false, false, false));
        assertEquals(List.of(ColonizationRules.MOON),
                ColonizationRules.problems(false, false, true, true, true, false, false, false));
        assertEquals(List.of(ColonizationRules.RESERVED),
                ColonizationRules.problems(false, false, true, true, false, false, true, false));
        assertEquals(List.of(ColonizationRules.NPC_ZONE),
                ColonizationRules.problems(false, false, true, true, false, false, false, true));
        assertEquals(500, ColonizationRules.settlers(false), 1e-9, "toda colonia tiene al menos 5 grupos");
        assertEquals(1000, ColonizationRules.settlers(true), 1e-9);
    }
}