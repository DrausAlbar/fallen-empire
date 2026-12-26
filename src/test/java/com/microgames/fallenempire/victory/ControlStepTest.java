package com.microgames.fallenempire.victory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyBuildingRepository;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.SystemBase;
import com.microgames.fallenempire.colony.SystemBaseRepository;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.fleet.MapFleetShip;
import com.microgames.fallenempire.fleet.MapFleetShipRepository;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.Sector;
import com.microgames.fallenempire.map.SectorRepository;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;
import com.microgames.fallenempire.victory.rules.ControlRules;

/** Control: poder político por sistema, sistema para el más fuerte, sector para quien tenga la mayoría. */
class ControlStepTest {

    private final ColonyFixture f = new ColonyFixture(2);
    private final MemoryTable<MapFleet> fleets = new MemoryTable<>("fe_map_fleet", 1);
    private final MemoryTable<MapFleetShip> ships = new MemoryTable<>("fe_map_fleet_ship", 1);
    private final MemoryTable<ShipClass> classes = new MemoryTable<>("fe_ship_class", 1);
    private final ControlStep step = new ControlStep(f.galaxies.repository(GalaxyRepository.class),
            f.sectors.repository(SectorRepository.class), f.systems.repository(StarSystemRepository.class),
            f.colonies.repository(ColonyRepository.class), f.buildings.repository(ColonyBuildingRepository.class),
            f.systemBases.repository(SystemBaseRepository.class), fleets.repository(MapFleetRepository.class),
            ships.repository(MapFleetShipRepository.class), classes.repository(FleetShipClassRepository.class),
            f.players.repository(GamePlayerRepository.class), f.log);
    private final Colony a = f.homeColony(100);
    private final Colony b = f.homeColony(200);

    private PulseContext pulse(long at) {
        return new PulseContext(f.game, at / 600, at, new Random(1));
    }

    private long logs(String prefix) {
        return f.logs.rows().stream().filter(l -> l.getTitle().startsWith(prefix)).count();
    }

    @Test
    void eachHomeSectorBelongsToItsEmpire() {
        step.run(pulse(600));
        StarSystem homeA = a.getPlanet().getSystem();
        assertEquals(a.getOwner().getId(), homeA.getControllerId());
        Sector sectorA = homeA.getSector();
        assertEquals(a.getOwner().getId(), sectorA.getControllerId());
        assertEquals(b.getOwner().getId(), b.getPlanet().getSystem().getSector().getControllerId());
        assertEquals(2, logs("Dominas el sector"));
        step.run(pulse(1200));
        assertEquals(2, logs("Dominas el sector"), "solo avisa al cambiar");
    }

    @Test
    void aStrongerRivalTakesTheSystemAndTheSector() {
        StarSystem homeA = a.getPlanet().getSystem();
        f.systemBases.repository(SystemBaseRepository.class).save(new SystemBase(homeA, b.getOwner(), 0));
        // Una base estelar de b en el sistema natal de a: 50 frente a los 10 + población de a.
        step.run(pulse(600));
        assertEquals(b.getOwner().getId(), homeA.getControllerId());
    }

    @Test
    void theRulesNeedAClearLeaderAndAMajority() {
        assertEquals(1L, ControlRules.leader(Map.of(1L, 5.0, 2L, 3.0)));
        assertNull(ControlRules.leader(new java.util.TreeMap<>(Map.of(1L, 5.0, 2L, 5.0))));
        assertNull(ControlRules.leader(Map.of()));
        assertEquals(1L, ControlRules.majority(Map.of(1L, 6.0, 2L, 4.0)));
        assertNull(ControlRules.majority(new java.util.TreeMap<>(Map.of(1L, 5.0, 2L, 5.0))));
        assertNull(ControlRules.majority(new java.util.TreeMap<>(Map.of(1L, 4.0, 2L, 3.0, 3L, 3.0))));
        assertEquals(10 + 3 + 2, ControlRules.colonyPower(1500, 2), 1e-9);
        assertEquals(2, ControlRules.fleetPower(2000), 1e-9);
    }
}