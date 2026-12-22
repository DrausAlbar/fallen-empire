package com.microgames.fallenempire.warfare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyBuilding;
import com.microgames.fallenempire.colony.ColonyBuildingRepository;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.fleet.FleetOrders;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.fleet.MapFleetShip;
import com.microgames.fallenempire.fleet.MapFleetShipRepository;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.HyperlaneRepository;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;
import com.microgames.fallenempire.warfare.rules.ImperialProtection;
import com.microgames.fallenempire.warfare.rules.NoProtection;
import com.microgames.fallenempire.warfare.rules.ShieldRules;
import com.microgames.fallenempire.warfare.rules.SiegeEffects;
import com.microgames.fallenempire.warfare.rules.SiegeObjective;
import com.microgames.fallenempire.warfare.rules.SiegeObjectives;
import com.microgames.fallenempire.warfare.rules.SiegeRules;

/** Asedio: declarar la intención, bloquear mientras se domina la órbita y avisar al empezar y al terminar. */
class SiegeStepTest {

    private final ColonyFixture f = new ColonyFixture(2);
    private final MemoryTable<Game> gameTable = new MemoryTable<>("fe_game", 1);
    private final MemoryTable<MapFleet> fleets = new MemoryTable<>("fe_map_fleet", 1);
    private final MemoryTable<MapFleetShip> ships = new MemoryTable<>("fe_map_fleet_ship", 1);
    private final MemoryTable<ShipClass> classes = new MemoryTable<>("fe_ship_class", 1);
    private final MemoryTable<ShipClassWeapon> loadouts = new MemoryTable<>("fe_ship_class_weapon", 1);
    private final FleetOrders fleetOrders = new FleetOrders(fleets.repository(MapFleetRepository.class),
            ships.repository(MapFleetShipRepository.class), classes.repository(FleetShipClassRepository.class),
            f.galaxies.repository(GalaxyRepository.class), f.systems.repository(StarSystemRepository.class),
            f.lanes.repository(HyperlaneRepository.class), f.queue, f.log);
    private final ColonyDefenses defenses = new ColonyDefenses(f.colonies.repository(ColonyRepository.class),
            f.buildings.repository(ColonyBuildingRepository.class), f.types.repository(ConstructionTypeRepository.class));
    private final SiegeStep step = new SiegeStep(fleets.repository(MapFleetRepository.class),
            ships.repository(MapFleetShipRepository.class), f.colonies.repository(ColonyRepository.class), defenses,
            catalog(), f.log, shields());
    private final SiegeOrders orders;
    private final Colony a = f.homeColony(100);
    private final Colony b = f.homeColony(200);

    SiegeStepTest() {
        ReflectionTestUtils.setField(f.game.getColony(), "peaceCycles", 0);
        Weapon cannon = new Weapon();
        ReflectionTestUtils.setField(cannon, "id", 1L);
        cannon.setCode("CANNON");
        cannon.setName("Cañón");
        cannon.setDamage(50);
        cannon.setPenetration(10);
        cannon.setCadence(1);
        cannon.setMagazineSize(1);
        ShipClass warship = shipClass(1, "WARSHIP", 0);
        shipClass(2, "HAULER", 0);
        ShipClass battery = shipClass(3, "DEF_BATTERY", 0);
        mount(1, warship, cannon);
        mount(2, battery, cannon);
        gameTable.repository(GameRepository.class).save(f.game);
        orders = new SiegeOrders(gameTable.repository(GameRepository.class),
                f.players.repository(GamePlayerRepository.class), fleets.repository(MapFleetRepository.class),
                ships.repository(MapFleetShipRepository.class), f.colonies.repository(ColonyRepository.class), catalog(),
                f.empires.repository(EmpireRepository.class), shields(), f.log);
    }

    private Shields shields() {
        return new Shields(f.empires.repository(EmpireRepository.class));
    }

    private CombatCatalog catalog() {
        return new CombatCatalog(classes.repository(FleetShipClassRepository.class),
                loadouts.repository(CombatLoadoutRepository.class));
    }

    private ShipClass shipClass(long id, String code, int unused) {
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", id);
        c.setCode(code);
        c.setName(code);
        c.setHull(100);
        c.setSignature(100);
        c.setSpeed(code.startsWith("DEF_") ? 0 : 100);
        c.setSize(ShipSize.MEDIUM);
        c.setValue(100);
        return classes.repository(FleetShipClassRepository.class).save(c);
    }

    private void mount(long id, ShipClass c, Weapon w) {
        ShipClassWeapon m = new ShipClassWeapon();
        ReflectionTestUtils.setField(m, "id", id);
        m.setShipClass(c);
        m.setSlot(1);
        m.setWeapon(w);
        m.setMounts(1);
        loadouts.repository(CombatLoadoutRepository.class).save(m);
    }

    private MapFleet fleet(Colony owner, Colony where, String code) {
        return fleetOrders.create(f.game, owner.getOwner(), where.getPlanet().getSystem(), "F" + owner.getId(),
                Map.of(code, 1));
    }

    private PulseContext pulse(long at) {
        return new PulseContext(f.game, at / 600, at, new Random(1));
    }

    private long logs(String prefix) {
        return f.logs.rows().stream().filter(l -> l.getTitle().startsWith(prefix)).count();
    }

    private List<String> declare(MapFleet fleet, Colony target, String objective) {
        return orders.declare(f.game.getId(), fleet.getOwner().getUserId(), fleet.getId(), target.getId(), objective);
    }

    @Test
    void anArmedFleetBlockadesAnUndefendedColony() {
        MapFleet raider = fleet(b, a, "WARSHIP");
        assertEquals(List.of(), declare(raider, a, SiegeObjectives.BLOCKADE));
        step.run(pulse(600));
        assertTrue(a.isBlockaded());
        assertEquals(1, logs(a.getName() + " bloqueada"));
        assertEquals(1, logs("Bloqueo de " + a.getName()));
        step.run(pulse(1200));
        assertEquals(1, logs(a.getName() + " bloqueada"), "solo avisa al empezar");
    }

    @Test
    void theOwnerArmedFleetOrDefensesContestTheOrbit() {
        MapFleet raider = fleet(b, a, "WARSHIP");
        declare(raider, a, SiegeObjectives.BLOCKADE);
        MapFleet guard = fleet(a, a, "WARSHIP");
        step.run(pulse(600));
        assertFalse(a.isBlockaded(), "una flota armada del dueño disputa la órbita");
        fleets.repository(MapFleetRepository.class).delete(guard);
        f.buildings.repository(ColonyBuildingRepository.class).save(new ColonyBuilding(a, 99, 0, "CON23", 1));
        step.run(pulse(1200));
        assertFalse(a.isBlockaded(), "las defensas en servicio también");
    }

    @Test
    void theBlockadeEndsWhenTheBesiegerLeaves() {
        MapFleet raider = fleet(b, a, "WARSHIP");
        declare(raider, a, SiegeObjectives.BLOCKADE);
        step.run(pulse(600));
        raider.startLeg(b.getPlanet().getSystem(), 600, 9999);
        assertFalse(raider.besieging(), "ponerse en marcha borra la intención");
        step.run(pulse(1200));
        assertFalse(a.isBlockaded());
        assertEquals(1, logs("Fin del bloqueo de " + a.getName()));
    }

    @Test
    void declaringNeedsAnArmedStoppedFleetBesideAHostileColony() {
        MapFleet hauler = fleet(b, a, "HAULER");
        assertEquals(List.of(SiegeRules.NOT_ARMED), declare(hauler, a, SiegeObjectives.BLOCKADE));
        MapFleet home = fleet(b, b, "WARSHIP");
        assertEquals(List.of(SiegeRules.NOT_HOSTILE), declare(home, a, SiegeObjectives.BLOCKADE),
                "la colonia no está en su sistema");
        MapFleet own = fleet(a, a, "WARSHIP");
        assertEquals(List.of(SiegeRules.NOT_HOSTILE), declare(own, a, SiegeObjectives.BLOCKADE));
        MapFleet raider = fleet(b, a, "WARSHIP");
        assertEquals(List.of(SiegeRules.NOT_READY), declare(raider, a, SiegeObjectives.RAID));
        assertEquals(List.of(SiegeOrders.NO_OBJECTIVE), declare(raider, a, "NOPE"));
    }

    @Test
    void anInvalidSiegeIsLiftedInThePulse() {
        MapFleet raider = fleet(b, a, "WARSHIP");
        declare(raider, a, SiegeObjectives.BLOCKADE);
        raider.setSiege(SiegeObjectives.BLOCKADE, b.getId());
        step.run(pulse(600));
        assertFalse(raider.besieging());
        assertEquals(1, logs(raider.getName() + " levanta el asedio"));
    }

    private Empire empire(Colony c) {
        return f.empires.repository(EmpireRepository.class).findByPlayerId(c.getOwner().getId()).orElseThrow();
    }

    @Test
    void noSiegeDuringThePeaceAtTheStart() {
        ReflectionTestUtils.setField(f.game.getColony(), "peaceCycles", 1000);
        MapFleet raider = fleet(b, a, "WARSHIP");
        assertEquals(List.of(ShieldRules.PEACE), declare(raider, a, SiegeObjectives.BLOCKADE));
    }

    @Test
    void newcomersCannotBeBesiegedAndLoseTheirShieldWhenTheyBesiege() {
        empire(a).setProtectedUntilGameSeconds(Long.MAX_VALUE / 2);
        MapFleet raider = fleet(b, a, "WARSHIP");
        assertEquals(List.of(ShieldRules.TARGET_SHIELDED), declare(raider, a, SiegeObjectives.BLOCKADE));
        MapFleet newcomer = fleet(a, b, "WARSHIP");
        assertEquals(List.of(), declare(newcomer, b, SiegeObjectives.BLOCKADE));
        assertTrue(empire(a).getProtectedUntilGameSeconds() < Long.MAX_VALUE / 2);
        assertEquals(1, logs("Pierdes la protección de novato"));
        assertEquals(List.of(), declare(raider, a, SiegeObjectives.BLOCKADE), "ya no está protegido");
    }

    @Test
    void theRulesShieldOnlyUnderImperialProtection() {
        assertTrue(ShieldRules.peace(new ImperialProtection(), 10, 1));
        assertFalse(ShieldRules.peace(new ImperialProtection(), ShieldRules.peaceEnds(1), 1));
        assertFalse(ShieldRules.peace(new NoProtection(), 10, 1));
        assertTrue(ShieldRules.shielded(new ImperialProtection(), 5000, 0, 6000));
        assertFalse(ShieldRules.shielded(new ImperialProtection(), 7000, 0, 6000));
        assertFalse(ShieldRules.shielded(new NoProtection(), 5000, 0, 6000));
    }

    @Test
    void imperialProtectionAllowsOnlyTheBlockade() {
        SiegeObjective raid = objective(new SiegeEffects(true, true, false));
        SiegeObjective conquest = objective(new SiegeEffects(true, false, true));
        SiegeObjective blockade = SiegeObjectives.REGISTRY.find(SiegeObjectives.BLOCKADE).orElseThrow();
        assertEquals(List.of(), SiegeRules.declare(true, true, true, blockade, new ImperialProtection()));
        assertEquals(List.of(SiegeRules.NOT_ALLOWED), SiegeRules.declare(true, true, true, raid,
                new ImperialProtection()));
        assertEquals(List.of(SiegeRules.NOT_ALLOWED), SiegeRules.declare(true, true, true, conquest,
                new ImperialProtection()));
        assertEquals(List.of(), SiegeRules.declare(true, true, true, conquest, new NoProtection()));
        assertEquals(List.of(SiegeRules.NOT_STOPPED), SiegeRules.declare(false, true, true, blockade,
                new NoProtection()));
    }

    private static SiegeObjective objective(SiegeEffects effects) {
        return new SiegeObjective() {
            @Override
            public String code() {
                return "TEST";
            }

            @Override
            public String name() {
                return "Prueba";
            }

            @Override
            public String description() {
                return "";
            }

            @Override
            public SiegeEffects effects() {
                return effects;
            }
        };
    }
}