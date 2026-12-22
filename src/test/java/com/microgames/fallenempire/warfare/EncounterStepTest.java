package com.microgames.fallenempire.warfare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.diplomacy.rules.TreatyType;
import com.microgames.fallenempire.diplomacy.rules.Relations;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.ColonyBuilding;
import com.microgames.fallenempire.colony.ColonyBuildingRepository;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.catalog.seed.ConstructionCatalogBaseline;
import com.microgames.fallenempire.fleet.FleetArrivalHandler;
import com.microgames.fallenempire.fleet.FleetOrders;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.fleet.MapFleetShip;
import com.microgames.fallenempire.fleet.MapFleetShipRepository;
import com.microgames.fallenempire.fleet.rules.FleetStance;
import com.microgames.fallenempire.game.engine.GameEvent;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.logistics.LogisticsOrder;
import com.microgames.fallenempire.logistics.LogisticsOrderRepository;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.HyperlaneRepository;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;
import com.microgames.fallenempire.warfare.rules.DefenseRules;
import com.microgames.fallenempire.warfare.rules.EncounterRules;
import com.microgames.fallenempire.warfare.rules.InterceptionRules;

/**
 * Encuentros: se abren con flotas hostiles paradas en el mismo sistema, combaten una ronda por pulso, se cierran al
 * irse o caer un bando y avisan.
 */
class EncounterStepTest {

    private final ColonyFixture f = new ColonyFixture(2);
    private final MemoryTable<MapFleet> fleets = new MemoryTable<>("fe_map_fleet", 1);
    private final MemoryTable<MapFleetShip> ships = new MemoryTable<>("fe_map_fleet_ship", 1);
    private final MemoryTable<ShipClass> classes = new MemoryTable<>("fe_ship_class", 1);
    private final MemoryTable<ShipClassWeapon> loadouts = new MemoryTable<>("fe_ship_class_weapon", 1);
    private final MemoryTable<LogisticsOrder> logisticsTable = new MemoryTable<>("fe_logistics_order", 1);
    private final MemoryTable<Encounter> encounterTable = new MemoryTable<>("fe_encounter", 1);
    private final FleetOrders fleetOrders = new FleetOrders(fleets.repository(MapFleetRepository.class),
            ships.repository(MapFleetShipRepository.class), classes.repository(FleetShipClassRepository.class),
            f.galaxies.repository(GalaxyRepository.class), f.systems.repository(StarSystemRepository.class),
            f.lanes.repository(HyperlaneRepository.class), f.queue, f.log);
    private final EncounterStep step = new EncounterStep(fleets.repository(MapFleetRepository.class),
            encounterTable.repository(EncounterRepository.class), f.log, f.players.repository(GamePlayerRepository.class),
            new EncounterCombat(fleets.repository(MapFleetRepository.class),
                    ships.repository(MapFleetShipRepository.class), fleetOrders,
                    f.colonies.repository(ColonyRepository.class),
                    logisticsTable.repository(LogisticsOrderRepository.class), f.log),
            catalog(), fleetOrders, new ColonyDefenses(f.colonies.repository(ColonyRepository.class),
                    f.buildings.repository(ColonyBuildingRepository.class),
                    f.types.repository(ConstructionTypeRepository.class)), shields());
    private final Colony a = f.homeColony(100);
    private final Colony b = f.homeColony(200);

    private Shields shields() {
        return new Shields(f.empires.repository(EmpireRepository.class));
    }

    private CombatCatalog catalog() {
        return new CombatCatalog(classes.repository(FleetShipClassRepository.class),
                loadouts.repository(CombatLoadoutRepository.class));
    }

    EncounterStepTest() {
        ReflectionTestUtils.setField(f.game.getColony(), "peaceCycles", 0);
        Weapon cannon = new Weapon();
        ReflectionTestUtils.setField(cannon, "id", 1L);
        cannon.setCode("CANNON");
        cannon.setName("Cañón");
        cannon.setDamage(50);
        cannon.setPenetration(10);
        cannon.setCadence(1);
        cannon.setMagazineSize(1);
        ShipClass warship = shipClass(1, "WARSHIP", 100);
        shipClass(2, "FORT", 1_000_000);
        ShipClassWeapon mount = new ShipClassWeapon();
        ReflectionTestUtils.setField(mount, "id", 1L);
        mount.setShipClass(warship);
        mount.setSlot(1);
        mount.setWeapon(cannon);
        mount.setMounts(1);
        loadouts.repository(CombatLoadoutRepository.class).save(mount);
        ShipClass battery = shipClass(3, ConstructionCatalogBaseline.BATTERY_CLASS, 100);
        battery.setSpeed(0);
        ShipClassWeapon gun = new ShipClassWeapon();
        ReflectionTestUtils.setField(gun, "id", 2L);
        gun.setShipClass(battery);
        gun.setSlot(1);
        gun.setWeapon(cannon);
        gun.setMounts(1);
        loadouts.repository(CombatLoadoutRepository.class).save(gun);
    }

    /** Una batería planetaria (CON23 del borrador, 2 unidades por nivel) en la colonia. */
    private ColonyBuilding battery(Colony colony, int level) {
        return f.buildings.repository(ColonyBuildingRepository.class)
                .save(new ColonyBuilding(colony, 99, 0, "CON23", level));
    }

    @Test
    void shieldedEmpiresNeitherOpenEncountersNorFight() {
        f.empires.repository(EmpireRepository.class).findByPlayerId(b.getOwner().getId()).orElseThrow()
                .setProtectedUntilGameSeconds(Long.MAX_VALUE / 2);
        armed(a, a, "WARSHIP", 1, FleetStance.TO_THE_DEATH);
        MapFleet newcomer = armed(b, a, "WARSHIP", 1, FleetStance.TO_THE_DEATH);
        step.run(pulse(600));
        assertTrue(encounterTable.rows().isEmpty());
        assertFalse(newcomer.isEngaged());
        ReflectionTestUtils.setField(f.game.getColony(), "peaceCycles", 1000);
        f.empires.repository(EmpireRepository.class).findByPlayerId(b.getOwner().getId()).orElseThrow()
                .setProtectedUntilGameSeconds(0);
        step.run(pulse(1200));
        assertTrue(encounterTable.rows().isEmpty(), "durante la paz nadie combate");
    }

    @Test
    void colonyDefensesFightHostileFleetsInTheirSystem() {
        battery(a, 1);
        MapFleet intruder = armed(b, a, "WARSHIP", 1, FleetStance.TO_THE_DEATH);
        step.run(pulse(600));
        Encounter e = encounterTable.rows().get(0);
        assertEquals(1, e.getRounds(), "las defensas abren el encuentro y combaten");
        assertTrue(fleets.rows().stream().noneMatch(x -> x.getId().equals(intruder.getId())));
        assertTrue(f.logs.rows().stream().anyMatch(l -> l.getTitle().startsWith("Combate en")
                && l.getPlayer().getId().equals(a.getOwner().getId())));
    }

    @Test
    void destroyedDefenseUnitsAreRepairedOutsideCombat() {
        ColonyBuilding guns = battery(a, 1);
        armed(b, a, "WARSHIP", 10, FleetStance.TO_THE_DEATH);
        step.run(pulse(600));
        assertEquals(2, guns.getDefenseLost(), "caen las dos unidades");
        assertEquals(1, guns.getLevel(), "el edificio no pierde niveles");
        fleets.rows().forEach(x -> x.startLeg(b.getPlanet().getSystem(), 600, 99999));
        step.run(pulse(1200));
        assertEquals(1, guns.getDefenseLost(), "se repara una por pulso sin combate");
        assertEquals(1, DefenseRules.units(1, 2, guns.getDefenseLost()));
    }

    private ShipClass shipClass(long id, String code, int hull) {
        ShipClass c = new ShipClass();
        ReflectionTestUtils.setField(c, "id", id);
        c.setCode(code);
        c.setName(code);
        c.setHull(hull);
        c.setSignature(100);
        c.setSpeed(100);
        c.setSize(ShipSize.MEDIUM);
        c.setValue(100);
        return classes.repository(FleetShipClassRepository.class).save(c);
    }

    private PulseContext pulse(long at) {
        return new PulseContext(f.game, at / 600, at, new Random(1));
    }

    private MapFleet fleet(Colony owner, Colony where) {
        return fleets.repository(MapFleetRepository.class)
                .save(new MapFleet(f.game, owner.getOwner(), where.getPlanet().getSystem(), "F"));
    }

    private MapFleet armed(Colony owner, Colony where, String code, int n, FleetStance stance) {
        MapFleet fleet = fleetOrders.create(f.game, owner.getOwner(), where.getPlanet().getSystem(), "F" + owner.getId(),
                Map.of(code, n));
        fleet.setStance(stance);
        return fleet;
    }

    private long logs(String prefix) {
        return f.logs.rows().stream().filter(l -> l.getTitle().startsWith(prefix)).count();
    }

    @Test
    void hostileFleetsInTheSameSystemOpenAnEncounterUntilOneLeaves() {
        fleet(a, a);
        MapFleet intruder = fleet(b, a);
        fleet(b, b);
        step.run(pulse(600));
        assertEquals(1, encounterTable.rows().size());
        Encounter e = encounterTable.rows().get(0);
        assertTrue(e.open());
        assertEquals(Set.of(a.getOwner().getId(), b.getOwner().getId()), e.ownerIds());
        assertEquals(2, logs("Flotas hostiles"), "un aviso a cada imperio");
        assertEquals(0, e.getRounds(), "sin naves armadas no hay ronda");

        step.run(pulse(1200));
        assertEquals(1, encounterTable.rows().size(), "el mismo encuentro sigue abierto");

        fleets.repository(MapFleetRepository.class).delete(intruder);
        step.run(pulse(1800));
        assertFalse(e.open());
        assertEquals(2, logs("Fin del encuentro"));
    }

    /** El mismo paso de encuentros con las relaciones que se le den (diplomacia, paso 11). */
    private EncounterStep stepWith(Relations relations) {
        return new EncounterStep(fleets.repository(MapFleetRepository.class),
                encounterTable.repository(EncounterRepository.class), f.log,
                f.players.repository(GamePlayerRepository.class),
                new EncounterCombat(fleets.repository(MapFleetRepository.class),
                        ships.repository(MapFleetShipRepository.class), fleetOrders,
                        f.colonies.repository(ColonyRepository.class),
                        logisticsTable.repository(LogisticsOrderRepository.class), f.log),
                catalog(), fleetOrders, new ColonyDefenses(f.colonies.repository(ColonyRepository.class),
                        f.buildings.repository(ColonyBuildingRepository.class),
                        f.types.repository(ConstructionTypeRepository.class)), shields(), (game, now) -> relations);
    }

    @Test
    void neutralEmpiresCrossWithoutEncounterUntilWar() {
        fleet(a, a);
        fleet(b, a);
        stepWith(Relations.none()).run(pulse(600));
        assertTrue(encounterTable.rows().isEmpty(), "sin tratados son neutrales: no hay encuentro");
        Relations war = new Relations(List.of(new Relations.Link(a.getOwner().getId(), b.getOwner().getId(),
                TreatyType.WAR)), Map.of(), Map.of());
        stepWith(war).run(pulse(1200));
        assertEquals(1, encounterTable.rows().size(), "en guerra sí");
    }

    @Test
    void ownFleetsTogetherAreNoEncounter() {
        fleet(a, a);
        fleet(a, a);
        step.run(pulse(600));
        assertTrue(encounterTable.rows().isEmpty());
    }

    @Test
    void aRoundDestroysTheWeakerFleetAndClosesTheEncounter() {
        MapFleet defender = armed(a, a, "WARSHIP", 10, FleetStance.TO_THE_DEATH);
        MapFleet intruder = armed(b, a, "WARSHIP", 1, FleetStance.TO_THE_DEATH);
        step.run(pulse(600));
        Encounter e = encounterTable.rows().get(0);
        assertEquals(1, e.getRounds());
        assertFalse(e.open(), "sin flotas hostiles frente a frente se cierra en el mismo pulso");
        assertTrue(fleets.rows().stream().noneMatch(x -> x.getId().equals(intruder.getId())), "la flota cae");
        assertTrue(fleets.rows().contains(defender));
        assertEquals(2, logs("Combate en"), "un informe de la ronda a cada imperio");
        assertTrue(f.logs.rows().stream().anyMatch(l -> l.getText().contains("ha sido destruida")));
        assertTrue(f.logs.rows().stream().anyMatch(l -> l.getText().contains("(1 ronda de combate)")));
    }

    @Test
    void aFleetRetreatsWhenItsStanceSaysSo() {
        armed(a, a, "WARSHIP", 10, FleetStance.TO_THE_DEATH);
        MapFleet intruder = armed(b, a, "FORT", 1, FleetStance.RETREAT);
        step.run(pulse(600));
        assertTrue(intruder.moving(), "se retira hacia su sistema");
        assertEquals(0, intruder.getCombatStartValue(), 1e-9);
        assertFalse(encounterTable.rows().get(0).open());
        MapFleetShip fort = ships.rows().stream().filter(s -> s.getFleet() == intruder).findFirst().orElseThrow();
        assertTrue(fort.getHullDamage() > 0, "el daño al casco se guarda");
    }

    @Test
    void engagedFleetsRetreatOnlyToANeighbourAfterTheNextRound() {
        armed(a, a, "FORT", 1, FleetStance.TO_THE_DEATH);
        MapFleet intruder = armed(b, a, "WARSHIP", 1, FleetStance.TO_THE_DEATH);
        step.run(pulse(600));
        assertTrue(intruder.isEngaged(), "frente a una flota hostil queda trabada");
        long here = intruder.getSystem().getId();
        long neighbour = fleetOrders.graph(f.game).get(here).get(0).to();
        long far = b.getPlanet().getSystem().getId();
        assertEquals(List.of(FleetOrders.ENGAGED_MOVE), fleetOrders.orderRetreat(f.game, intruder.getOwner(), intruder,
                far));
        assertEquals(List.of(), fleetOrders.orderRetreat(f.game, intruder.getOwner(), intruder, neighbour));
        assertFalse(intruder.moving(), "no sale hasta la próxima ronda");

        step.run(pulse(1200));
        assertTrue(intruder.moving(), "sale tras la ronda");
        assertEquals(neighbour, intruder.getNextSystem().getId());
        assertFalse(intruder.isEngaged());
        assertTrue(f.logs.rows().stream().anyMatch(l -> l.getText().contains("se retira por orden")));
    }

    @Test
    void reinforcementsJoinTheNextRoundAndAreReported() {
        armed(a, a, "FORT", 1, FleetStance.TO_THE_DEATH);
        armed(b, a, "WARSHIP", 1, FleetStance.TO_THE_DEATH);
        step.run(pulse(600));
        armed(a, a, "FORT", 1, FleetStance.TO_THE_DEATH);
        step.run(pulse(1200));
        assertEquals(2, encounterTable.rows().get(0).getRounds());
        assertTrue(f.logs.rows().stream().anyMatch(l -> l.getText().contains("se une al combate")));
        assertTrue(f.logs.rows().stream().anyMatch(l -> l.getText().contains("Llegan refuerzos enemigos")));
    }

    @Test
    void anArmedInterceptingFleetStopsHostileFleetsPassingThrough() {
        armed(a, a, "WARSHIP", 3, FleetStance.PRUDENT);
        MapFleet passing = passingThrough();
        handler().handle(f.game, new GameEvent(f.game, 100, FleetOrders.ARRIVAL_EVENT, passing.getId(), "", 0));
        assertFalse(passing.moving(), "se queda en el sistema");
        assertEquals(a.getPlanet().getSystem().getId(), passing.getSystem().getId());
        assertTrue(passing.isEngaged());
        assertTrue(passing.routeIds().isEmpty());
        assertEquals(1, logs(passing.getName() + " interceptada"));
    }

    @Test
    void fleetsThatAvoidCombatLetHostileFleetsPass() {
        armed(a, a, "WARSHIP", 3, FleetStance.RETREAT);
        MapFleet passing = passingThrough();
        handler().handle(f.game, new GameEvent(f.game, 100, FleetOrders.ARRIVAL_EVENT, passing.getId(), "", 0));
        assertTrue(passing.moving(), "sigue su viaje");
        assertFalse(passing.isEngaged());
        assertFalse(InterceptionRules.intercepts(1, FleetStance.TO_THE_DEATH, false, 2), "sin armas no intercepta");
        assertFalse(InterceptionRules.intercepts(1, FleetStance.PRUDENT, true, 1), "no a las propias");
    }

    private FleetArrivalHandler handler() {
        return new FleetArrivalHandler(fleets.repository(MapFleetRepository.class), fleetOrders,
                List.of(new FleetInterceptor(fleets.repository(MapFleetRepository.class),
                        ships.repository(MapFleetShipRepository.class), catalog(), f.log, shields())));
    }

    /** Una flota de b que llega al sistema de a desde un vecino y aún tiene que seguir. */
    private MapFleet passingThrough() {
        long s = a.getPlanet().getSystem().getId();
        long from = fleetOrders.graph(f.game).get(s).get(0).to();
        StarSystem origin = f.systems.repository(StarSystemRepository.class).findById(from).orElseThrow();
        MapFleet passing = fleetOrders.create(f.game, b.getOwner(), origin, "Paso", Map.of("WARSHIP", 1));
        passing.startLeg(a.getPlanet().getSystem(), 0, 100);
        passing.setRouteIds(List.of(from));
        return passing;
    }

    @Test
    void theRulesFindHostileSystemsInOrder() {
        Map<Long, Set<Long>> found = EncounterRules.encounters(List.of(new EncounterRules.Presence(5, 1),
                new EncounterRules.Presence(5, 2), new EncounterRules.Presence(3, 1), new EncounterRules.Presence(3, 1),
                new EncounterRules.Presence(2, 4), new EncounterRules.Presence(2, 3)));
        assertEquals(List.of(2L, 5L), List.copyOf(found.keySet()));
        assertEquals("3,4", EncounterRules.format(found.get(2L)));
    }
}
