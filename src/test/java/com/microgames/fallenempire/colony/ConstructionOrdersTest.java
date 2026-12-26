package com.microgames.fallenempire.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.map.catalog.DistrictRules;
import com.microgames.fallenempire.colony.rules.BuildCosts;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.rules.BuildRules;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.game.engine.GameEvent;
import com.microgames.fallenempire.game.rules.ColonyRules;

/** Obras de una colonia: encargar, cola, fin por evento y cancelar. */
class ConstructionOrdersTest {

    private static final String HEMATITE = "RES002";
    private static final String MINE = "CON07";
    private static final String WAREHOUSE = "CON03";

    private final ColonyFixture f = new ColonyFixture(2);
    private final Colony home = f.homeColony(100);
    private final Empire empire = f.empires.rows().get(0);

    ConstructionOrdersTest() {
        f.supply(home);
    }

    private ConstructionDoneHandler handler() {
        return new ConstructionDoneHandler(f.constructions.repository(ColonyConstructionRepository.class), f.orders);
    }

    @Test
    void anOrderIsPaidAndTheFirstOneStartsWithItsEvent() {
        int ore = f.positionWithSource(home, HEMATITE);
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 1000));
        assertEquals(ColonyRules.STANDARD_STARTING_CREDITS - 1500, empire.getCredits());
        ColonyConstruction c = f.constructions.rows().get(0);
        assertTrue(c.running());
        assertEquals(1000 + 7200, c.getEndsAtGameSeconds());
        GameEvent e = f.events.rows().get(0);
        assertEquals(ConstructionOrders.DONE_EVENT, e.getType());
        assertEquals(c.getId(), e.getRefId());
        assertEquals(c.getEndsAtGameSeconds(), e.getAtGameSeconds());
    }

    @Test
    void theDistrictDecidesAndTheSlotMustBeFree() {
        int ore = f.positionWithSource(home, HEMATITE);
        assertEquals(List.of(BuildRules.NO_DEPOSIT),
                f.orders.order(f.game, home.getOwner(), home, ore, 1, "CON08", 0));
        assertEquals(List.of("Esto no se construye en el distrito orbital."),
                f.orders.order(f.game, home.getOwner(), home, ColonyLayout.ORBITAL_POSITION, 1, MINE, 0));
        assertEquals(List.of("Esa ranura no existe."), f.orders.order(f.game, home.getOwner(), home, ore,
                slotsOf(ore) + 1, MINE, 0));
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 0));
        assertEquals(List.of("Ya hay una obra en esa ranura."),
                f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 0));
        assertEquals(List.of("Esa construcción no existe."),
                f.orders.order(f.game, home.getOwner(), home, ore, 2, "NOPE", 0));
    }

    @Test
    void finishingRaisesTheBuildingAndStartsTheNext() {
        int ore = f.positionWithSource(home, HEMATITE);
        f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 0);
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, ColonyLayout.ORBITAL_POSITION, 1,
                WAREHOUSE, 0));
        ColonyConstruction first = f.constructions.rows().get(0);
        ColonyConstruction second = f.constructions.rows().get(1);
        assertFalse(second.running(), "la segunda espera");

        handler().handle(f.game, f.events.rows().get(0));
        ColonyBuilding mine = f.buildings.rows().get(0);
        assertEquals(MINE, mine.getTypeCode());
        assertEquals(1, mine.getLevel());
        assertEquals(ore, mine.getPosition());
        assertTrue(second.running());
        assertEquals(first.getEndsAtGameSeconds(), second.getStartedAtGameSeconds());
        assertEquals(1, f.constructions.rows().size());
        assertTrue(f.logs.rows().stream().anyMatch(l -> l.getTitle().startsWith("Obra terminada")));

        // subir de nivel la mina: antes, el centro de gobierno
        assertEquals(List.of("El centro de gobierno local limita los edificios a nivel 1: súbelo antes."),
                f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 9000));
        f.government(home, 2);
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 9000));
        assertEquals(2, f.constructions.rows().get(1).getTargetLevel());
        assertEquals(2700, f.constructions.rows().get(1).getCostCredits(), "× 1,8");
        assertEquals("RES016=16;RES029=11", f.constructions.rows().get(1).getCostGoods());
    }

    @Test
    void cancellingRefundsAndAStaleEventDoesNothing() {
        int ore = f.positionWithSource(home, HEMATITE);
        f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 0);
        f.orders.order(f.game, home.getOwner(), home, 0, 1, WAREHOUSE, 0);
        long before = empire.getCredits();
        ColonyConstruction running = f.constructions.rows().get(0);
        GameEvent stale = f.events.rows().get(0);
        assertEquals(List.of(), f.orders.cancel(f.game, home.getOwner(), running, 500));
        assertEquals(before + 1500, empire.getCredits());
        ColonyConstruction next = f.constructions.rows().get(0);
        assertTrue(next.running(), "empieza la siguiente");
        assertEquals(500, next.getStartedAtGameSeconds());

        handler().handle(f.game, stale);
        assertTrue(f.buildings.rows().isEmpty(), "el evento de la cancelada no hace nada");
    }

    @Test
    void creditsAndOwnershipAreChecked() {
        Colony other = f.homeColony(200);
        int ore = f.positionWithSource(home, HEMATITE);
        assertEquals(List.of("No es tu colonia."), f.orders.order(f.game, other.getOwner(), home, ore, 1, MINE, 0));
        empire.setCredits(10);
        assertEquals(List.of("No tienes créditos suficientes: cuesta 1500."),
                f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 0));
    }

    @Test
    void goodsArePaidFromTheWarehouseAndRefunded() {
        int ore = f.positionWithSource(home, HEMATITE);
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 0));
        assertEquals(985, f.warehouse.amount(home, "RES063"), 1e-9, "15 de metal: 1 por cada 100 créditos");
        assertEquals(List.of(), f.orders.cancel(f.game, home.getOwner(), f.constructions.rows().get(0), 10));
        assertEquals(1000, f.warehouse.amount(home, "RES063"), 1e-9);

        f.warehouse.takeUpTo(home, "RES063", 997);
        long credits = empire.getCredits();
        assertEquals(List.of("Faltan mercancías en el almacén: Metal (3 de 15)."),
                f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 0));
        assertEquals(credits, empire.getCredits(), "sin mercancías no se cobra nada");
    }

    @Test
    void aBuildingSpecializesFromLevelThreeAndChangingIsPaid() {
        ColonyBuilding refinery = f.buildings.repository(ColonyBuildingRepository.class)
                .save(new ColonyBuilding(home, 1, 1, "CON11", 2));
        ColonyEconomy.Catalog catalog = f.economy.catalog();
        assertEquals(List.of("Un edificio se especializa desde el nivel 3."),
                f.orders.specialize(home.getOwner(), refinery, catalog, "REC001"));
        refinery.setLevel(3);
        assertEquals(List.of("Esa receta no es de este edificio."),
                f.orders.specialize(home.getOwner(), refinery, catalog, "REC010"));
        long before = empire.getCredits();
        assertEquals(List.of(), f.orders.specialize(home.getOwner(), refinery, catalog, "REC001"));
        assertEquals(before, empire.getCredits(), "la primera, gratis");
        assertEquals(List.of(), f.orders.specialize(home.getOwner(), refinery, catalog, "REC002"));
        assertEquals(before - 8000, empire.getCredits(), "2500 × 3,2");
        assertEquals("REC002", refinery.getSpecialization());
        empire.setCredits(7999);
        assertEquals(List.of("No tienes créditos suficientes: cuesta 8000."),
                f.orders.specialize(home.getOwner(), refinery, catalog, "REC001"));
        ColonyBuilding mine = f.buildings.repository(ColonyBuildingRepository.class)
                .save(new ColonyBuilding(home, 1, 2, MINE, 3));
        assertEquals(List.of("Ese edificio no se especializa."),
                f.orders.specialize(home.getOwner(), mine, catalog, "REC001"));
    }

    @Test
    void aDistrictIsSpecializedFromLevelThreeAndChangingItIsAWork() {
        ConstructionType type = f.types.rows().stream().filter(t -> t.getCode().equals("CON47")).findFirst().orElseThrow();
        ColonyBuilding office = f.buildings.repository(ColonyBuildingRepository.class)
                .save(new ColonyBuilding(home, 1, 1, "CON47", 2));
        assertEquals(List.of("Un distrito se especializa con su gobierno de distrito a nivel 3."),
                specialize(office, type, "FARMING"));
        office.setLevel(3);
        assertEquals(List.of("Esa especialización no existe."), specialize(office, type, "REC001"));
        empire.setCredits(499);
        assertEquals(List.of("No tienes créditos suficientes: cuesta 500."), specialize(office, type, "FARMING"));
        assertEquals("", office.getSpecialization());
        empire.setCredits(700);
        assertEquals(List.of(), specialize(office, type, "FARMING"));
        assertEquals("FARMING", office.getSpecialization(), "la primera, al momento");
        assertEquals(200, empire.getCredits());
        assertEquals(List.of("El distrito ya tiene esa especialización."), specialize(office, type, "FARMING"));

        empire.setCredits(9599);
        assertEquals(List.of("No tienes créditos suficientes: cuesta 9600."), specialize(office, type, "INDUSTRY"));
        empire.setCredits(10_000);
        assertEquals(List.of(), specialize(office, type, "INDUSTRY"));
        assertEquals(400, empire.getCredits());
        assertEquals("FARMING", office.getSpecialization(), "la anterior vale hasta que termina");
        ColonyConstruction c = f.constructions.rows().get(0);
        assertEquals(1000 + (long) (14400 * 1.5 * 1.5), c.getEndsAtGameSeconds());
        assertEquals(List.of("Ya hay una obra en esa ranura."), specialize(office, type, "ENERGY"));
        assertEquals(List.of(), f.orders.cancel(f.game, home.getOwner(), c, 1000));
        assertEquals(10_000, empire.getCredits(), "cancelar lo devuelve");

        specialize(office, type, "INDUSTRY");
        handler().handle(f.game, f.events.rows().get(f.events.rows().size() - 1));
        assertEquals("INDUSTRY", office.getSpecialization());
        assertEquals(3, office.getLevel());
        assertTrue(f.constructions.rows().isEmpty());
        assertEquals(List.of(), f.orders.demolish(f.game, home.getOwner(), office, 0));
        handler().handle(f.game, f.events.rows().get(f.events.rows().size() - 1));
        assertEquals("", office.getSpecialization(), "por debajo del nivel 3 se pierde");
    }

    private List<String> specialize(ColonyBuilding office, ConstructionType type, String choice) {
        return f.orders.specializeDistrict(f.game, home.getOwner(), office, type, choice, 1000);
    }

    @Test
    void anExtractorOnlyGoesOnItsDepositAndAnotherBuildingCoversIt() {
        int ore = f.positionWithSource(home, HEMATITE);
        assertEquals(List.of(BuildRules.NO_DEPOSIT),
                f.orders.order(f.game, home.getOwner(), home, ore, 3, MINE, 0), "la ranura 3 no tiene yacimiento");
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, ore, 2, WAREHOUSE, 0),
                "encima de un yacimiento cabe cualquier otro");
        assertTrue(f.sites.deposit(home, ore, 2).isPresent(), "tapado, pero sigue ahí");
    }

    @Test
    void theHydroponicFarmIsBuiltWhereTheFarmCannotBe() {
        var types = f.types.repository(com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository.class);
        var farm = types.findByCode("CON10").orElseThrow();
        List<BuildRules.Site> sites = f.sites.districts(home).stream()
                .map(d -> f.sites.site(home, d.getPosition()).orElseThrow()).toList();
        int with = sites.stream().filter(s -> BuildRules.placeProblem(farm, s) == null).findFirst().orElseThrow()
                .position();
        assertEquals(List.of("En este distrito se construye en su lugar: Granja."),
                f.orders.order(f.game, home.getOwner(), home, with, freeSlot(with), "CON28", 0));
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, with, freeSlot(with), "CON10", 0));
        farm.setExcludedZones(String.join(",", f.sites.site(home, with).orElseThrow().zones()));
        types.save(farm);
        int other = freeSlot(with) + 1;
        assertEquals(List.of(BuildRules.EXCLUDED_ZONE),
                f.orders.order(f.game, home.getOwner(), home, with, other, "CON10", 0));
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, with, other, "CON28", 0));
    }

    private int freeSlot(int position) {
        return java.util.stream.IntStream.rangeClosed(1, slotsOf(position))
                .filter(s -> f.building(home, position, s).isEmpty()).findFirst().orElseThrow();
    }

    /** Un edificio de ese nivel en el primer distrito natural. */
    private ColonyBuilding built(int slot, String type, int level) {
        return f.buildings.repository(ColonyBuildingRepository.class)
                .save(new ColonyBuilding(home, 1, slot, type, level));
    }

    @Test
    void demolishingTakesOneLevelAtATimeForHalfItsTimeAndNothingElse() {
        ColonyBuilding refinery = built(1, "CON11", 3);
        refinery.setSpecialization("REC001");
        long credits = empire.getCredits();
        double metal = f.warehouse.amount(home, "RES063");
        assertEquals(List.of(), f.orders.demolish(f.game, home.getOwner(), refinery, 1000));
        ColonyConstruction c = f.constructions.rows().get(0);
        assertTrue(c.isDemolition() && c.running());
        assertEquals(2, c.getTargetLevel());
        var type = f.types.rows().stream().filter(t -> t.getCode().equals("CON11")).findFirst().orElseThrow();
        assertEquals(1000 + Math.round(BuildCosts.seconds(type, 3) * 0.5), c.getEndsAtGameSeconds());
        assertEquals(3, refinery.getLevel(), "funciona hasta que termina");
        assertEquals(List.of("Ya hay una obra en esa ranura."),
                f.orders.demolish(f.game, home.getOwner(), refinery, 1000));
        handler().handle(f.game, f.events.rows().get(0));
        assertEquals(2, refinery.getLevel());
        assertEquals("", refinery.getSpecialization(), "por debajo del nivel 3 no hay especialización");
        assertTrue(f.constructions.rows().isEmpty());
        assertEquals(credits, empire.getCredits(), "ni cuesta ni devuelve");
        assertEquals(metal, f.warehouse.amount(home, "RES063"), 1e-9);
        assertTrue(f.logs.rows().get(f.logs.rows().size() - 1).getText().contains("baja al nivel 2"));
    }

    @Test
    void demolishingTheLastLevelFreesTheSlotAndItsDeposit() {
        int ore = f.positionWithSource(home, HEMATITE);
        ColonyBuilding warehouse = f.buildings.repository(ColonyBuildingRepository.class)
                .save(new ColonyBuilding(home, ore, 1, WAREHOUSE, 1));
        assertEquals(List.of(), f.orders.demolish(f.game, home.getOwner(), warehouse, 0));
        assertEquals(List.of("Ya hay una obra en esa ranura."),
                f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 0));
        handler().handle(f.game, f.events.rows().get(0));
        assertTrue(f.building(home, ore, 1).isEmpty());
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 9000));
    }

    @Test
    void aDemolitionCanBeCancelledAndSomeBuildingsCannotBeDemolished() {
        ColonyBuilding warehouse = built(1, WAREHOUSE, 1);
        long credits = empire.getCredits();
        assertEquals(List.of(), f.orders.demolish(f.game, home.getOwner(), warehouse, 0));
        assertEquals(List.of(), f.orders.cancel(f.game, home.getOwner(), f.constructions.rows().get(0), 10));
        assertEquals(credits, empire.getCredits());
        handler().handle(f.game, f.events.rows().get(0));
        assertEquals(1, warehouse.getLevel(), "cancelada, no pasa nada");
        ColonyBuilding government = f.government(home, 2);
        assertEquals(List.of(BuildRules.NOT_DEMOLISHABLE),
                f.orders.demolish(f.game, home.getOwner(), government, 0));
        Colony other = f.homeColony(200);
        assertEquals(List.of("No es tu colonia."), f.orders.demolish(f.game, other.getOwner(), warehouse, 0));
    }

    @Test
    void aDistrictHasOnlyOneOfficeButTheColonyCanHaveMore() {
        empire.setCredits(1_000_000);
        String office = com.microgames.fallenempire.colony.catalog.seed.ConstructionCatalogBaseline.DISTRICT_OFFICE_CODE;
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, 1, 1, office, 0));
        assertEquals(List.of(BuildRules.ONE_PER_DISTRICT),
                f.orders.order(f.game, home.getOwner(), home, 1, 2, office, 0), "también si está en obras");
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, 2, 1, office, 0));
        assertEquals(List.of("Esto no se construye en el distrito orbital."),
                f.orders.order(f.game, home.getOwner(), home, ColonyLayout.ORBITAL_POSITION, 1, office, 0));
    }

    @Test
    void theQueueHasALimit() {
        empire.setCredits(1_000_000);
        for (int slot = 1; slot <= Math.min(ColonyLayout.MAX_QUEUE - 1, DistrictRules.ORBITAL_SLOTS); slot++) {
            assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, 0, slot, WAREHOUSE, 0));
        }
        int ore = f.positionWithSource(home, HEMATITE);
        assertEquals(List.of(), f.orders.order(f.game, home.getOwner(), home, ore, 1, MINE, 0));
        assertEquals(List.of("La cola de obras está llena (" + ColonyLayout.MAX_QUEUE + ")."),
                f.orders.order(f.game, home.getOwner(), home, ore, 2, MINE, 0));
    }

    @Test
    void theWarehouseGrowsWithItsBuildingsAndDropsWhatDoesNotFit() {
        assertEquals(0, f.warehouse.open(home).warehouse().total(), "sin edificios no hay almacén");
        f.orders.order(f.game, home.getOwner(), home, 0, 1, WAREHOUSE, 0);
        handler().handle(f.game, f.events.rows().get(0));
        assertEquals(2_000, f.warehouse.open(home).warehouse().total());
        String done = f.logs.rows().get(f.logs.rows().size() - 1).getText();
        assertTrue(done.contains("de espacio general sin repartir"), done);
        List.copyOf(f.stocks.rows()).forEach(s -> {
            s.setAmount(0);
            s.setAssigned(0);
        });
        assertEquals(0, f.warehouse.add(home, HEMATITE, 1_500), "nada se reparte solo");
        f.warehouse.open(home).ledger().increase(HEMATITE, 1_500);
        f.warehouse.open(home).ledger().increase("RES003", 5_000);
        assertEquals(1_500, f.warehouse.add(home, HEMATITE, 1_500));
        assertEquals(500, f.warehouse.add(home, "RES003", 5_000));
        assertTrue(f.warehouse.take(home, HEMATITE, 400));
        assertFalse(f.warehouse.take(home, HEMATITE, 2_000));
        assertEquals(1_600, f.warehouse.open(home).ledger().stored());
    }

    /** Cupos del distrito de esa posición en el natal. */
    private int slotsOf(int position) {
        return f.districts.rows().stream().filter(d -> d.getPlanet() == home.getPlanet() && d.getPosition() == position)
                .findFirst().orElseThrow().getSlots();
    }
}
