package com.microgames.fallenempire.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.StorageSpace;
import com.microgames.fallenempire.colony.rules.ColonyLayout;
import com.microgames.fallenempire.colony.rules.EnergyBalance;
import com.microgames.fallenempire.colony.rules.ReserveGoal;
import com.microgames.fallenempire.colony.rules.StopReason;
import com.microgames.fallenempire.colony.rules.StorageLedger;
import com.microgames.fallenempire.colony.rules.Warehouse;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.game.engine.EmpireLogEntry;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.engine.PulseContext;

/** El almacén de una colonia en marcha: producción sin sitio, reservas de infraestructura y el reparto del jugador. */
class ColonyStorageTest {

    private static final String METAL = "RES063";
    private static final String CARBON = "RES012";
    private static final String STEEL = "RES016";
    private static final String WATER = Warehouse.WATER_CODE;
    /** Lo trae la logística. */
    private static final String BROUGHT = "RES017";

    private final ColonyFixture f = new ColonyFixture(2);
    private final Colony home = f.homeColony(100);
    private final ColonyBuildingRepository buildings = f.buildings.repository(ColonyBuildingRepository.class);
    private final StorageService service = new StorageService(f.colonies.repository(ColonyRepository.class), f.warehouse,
            f.catalog.economy.resources.repository(ResourceRepository.class), f.economy,
            new ExpectedGoods(f.warehouse, f.flows, f.stops, List.of(root -> Set.of(BROUGHT))));

    ColonyStorageTest() {
        List.copyOf(f.buildings.rows()).forEach(buildings::delete);
        home.setPopulation(100_000);
        f.government(home, 1);
    }

    private ColonyBuilding build(int slot, String type, int level) {
        return buildings.save(new ColonyBuilding(home, ColonyLayout.ORBITAL_POSITION, slot, type, level));
    }

    /** Una refinería de nivel 1 con todo su trabajo en el acero, con ingredientes de sobra. */
    private ColonyBuilding refinery() {
        ColonyBuilding b = buildings.save(new ColonyBuilding(home, 1, 1, "CON11", 1));
        b.setAllocation("REC001=100");
        f.put(home, METAL, 1000);
        f.put(home, CARBON, 1000);
        return b;
    }

    private void produce() {
        produce(600);
    }

    private void produce(long at) {
        f.production.run(new PulseContext(f.game, 1, at, new Random(1)));
    }

    private List<String> notices() {
        return f.logs.rows().stream().filter(e -> e.getKind() == LogKind.NOTICE).map(EmpireLogEntry::getText).toList();
    }

    @Test
    void aFullStorageStopsTheFactoryAndIsNotifiedOnce() {
        refinery();
        for (int i = 0; i < 80; i++) {
            produce(600L * i);
        }
        assertEquals(List.of("Sin espacio para Acero: Refinería metalúrgica."), notices());
        assertEquals(List.of(StopReason.SPACE), f.stops.ofStore(home).stream().map(ColonyStops.Stop::reason).toList());

        f.warehouse.takeUpTo(home, STEEL, 100);
        assertEquals(List.of(), f.stops.ofStore(home), "ya cabe");
        long later = 600L * 80 + StopNotices.QUIET_SECONDS;
        for (int i = 0; i < 80; i++) {
            produce(later + 600L * i);
        }
        assertEquals(2, notices().size(), "tras un ciclo sin el problema, avisa otra vez");
    }

    @Test
    void aMissingIngredientStopsTheFactoryAndIsNotified() {
        refinery();
        f.warehouse.takeUpTo(home, CARBON, 1000);
        for (int i = 0; i < 30; i++) {
            produce(600L * i);
        }
        assertEquals(List.of("Falta Carbono: Refinería metalúrgica."), notices());
        ColonyStops.Stop stop = f.stops.ofStore(home).get(0);
        assertEquals(CARBON, stop.code());
        assertEquals(STEEL, stop.product());
        f.put(home, CARBON, 100);
        assertEquals(List.of(), f.stops.ofStore(home));
    }

    @Test
    void theMissingBasicNeedsOfThePeopleAreNotified() {
        f.population.run(new PulseContext(f.game, 1, 600, new Random(1)));
        f.population.run(new PulseContext(f.game, 2, 1200, new Random(1)));
        assertEquals(1, notices().size(), "mientras dura, no se repite");
        assertTrue(notices().get(0).contains("Agua"), notices().get(0));
    }

    private double amount(String code) {
        return f.warehouse.amount(home, code);
    }

    @Test
    void everyGoodHasItsStorageType() {
        assertTrue(f.catalog.economy.resources.rows().stream().filter(r -> r.getScope() == ResourceScope.GOOD)
                .allMatch(r -> r.getChosenStorageType() != null));
    }

    @Test
    void aFullProductStopsItsRecipeWithoutSpendingIngredients() {
        refinery();
        assertEquals(100, f.warehouse.open(home).ledger().limit(STEEL), "el depósito de la refinería");
        for (int i = 0; i < 60; i++) {
            produce();
        }
        assertEquals(100, amount(STEEL), 1e-9, "aunque quede espacio libre, el límite no sube solo");
        assertEquals(900, amount(METAL), 1e-9, "solo gasta lo de los 100 que caben");
        produce();
        assertEquals(900, amount(METAL), 1e-9);
        f.warehouse.takeUpTo(home, STEEL, 2);
        produce();
        assertEquals(100, amount(STEEL), 1e-9, "hace la parte que cabe");
        assertEquals(898, amount(METAL), 1e-9);
    }

    @Test
    void theFreeSpaceIsSharedAmongTheResourcesInUse() {
        long game = f.game.getId();
        long id = home.getId();
        assertEquals(List.of(), service.change(game, 100, id, STEEL, 10, true));
        assertEquals(List.of(), service.share(game, 100, id, "INDUSTRIAL"));
        assertEquals(260, limit(STEEL), "los 10 que tenía y la mitad de los 490, de 10 en 10");
        assertEquals(240, limit(BROUGHT), "se espera: también le toca");
        assertEquals(0, limit(METAL), "el que no se usa no recibe nada");
        assertEquals(List.of(StorageService.NOTHING_FREE), service.share(game, 100, id, "INDUSTRIAL"));
        assertEquals(List.of(StorageService.NO_USERS), service.share(game, 100, id, "MILITARY"));
        assertEquals(List.of(StorageService.NO_TYPE), service.share(game, 100, id, "WATER"));
        assertEquals(List.of(StorageService.NOT_YOURS), service.share(game, 200, id, "INDUSTRIAL"));
    }

    private long limit(String code) {
        return f.warehouse.open(home).ledger().limit(code);
    }

    private List<String> remove(String code) {
        return service.remove(f.game.getId(), 100, home.getId(), code);
    }

    @Test
    void anEmptyResourceThatIsNotExpectedCanBeRemovedFromTheList() {
        long game = f.game.getId();
        service.change(game, 100, home.getId(), STEEL, 100, true);
        assertEquals(List.of(), remove(STEEL));
        assertTrue(f.warehouse.open(home).unlisted(STEEL));
        assertEquals(0, f.warehouse.open(home).ledger().limit(STEEL), "libera lo asignado");

        assertEquals(List.of(), service.change(game, 100, home.getId(), STEEL, 100, true));
        assertFalse(f.warehouse.open(home).unlisted(STEEL), "al añadirlo, vuelve");
        f.put(home, STEEL, 5);
        assertEquals(List.of(StorageService.NOT_EMPTY), remove(STEEL));
        assertEquals(List.of(StorageService.EXPECTED), remove(BROUGHT), "viene de camino");
        assertEquals(List.of(StorageService.NOT_YOURS), service.remove(game, 200, home.getId(), STEEL));
    }

    @Test
    void whatIsProducedOrMissedByABuildingCannotBeRemoved() {
        refinery();
        assertEquals(List.of(StorageService.EXPECTED), remove(STEEL), "se fabrica");
        f.warehouse.takeUpTo(home, CARBON, 1000);
        for (int i = 0; i < 30; i++) {
            produce(600L * i);
        }
        assertEquals(List.of(StorageService.EXPECTED), remove(CARBON), "la refinería está parada esperándolo");
    }

    @Test
    void thePlayerSharesTheSpace() {
        long game = f.game.getId();
        long id = home.getId();
        assertEquals(List.of(), service.change(game, 100, id, STEEL, 100, true));
        assertEquals(List.of(), service.change(game, 100, id, STEEL, 1000, true));
        assertEquals(500, f.warehouse.open(home).ledger().limit(STEEL), "los 500 del centro de gobierno");
        assertEquals(List.of(StorageService.NO_ROOM), service.change(game, 100, id, STEEL, 10, true));
        assertEquals(List.of(), service.change(game, 100, id, STEEL, 1000, false));
        assertEquals(List.of(StorageService.AT_MINIMUM), service.change(game, 100, id, STEEL, 10, false));
        assertEquals(List.of(StorageService.NO_STEP), service.change(game, 100, id, STEEL, 7, true));
        assertEquals(List.of(StorageService.NOT_YOURS), service.change(game, 200, id, STEEL, 10, true));
        assertEquals(List.of(StorageService.NO_RESOURCE), service.change(game, 100, id, "RES001", 10, true));
    }

    @Test
    void theWaterReserveFillsFirstAndOnlyPeopleDrinkIt() {
        build(1, "CON43", 1);
        service.change(f.game.getId(), 100, home.getId(), WATER, 100, true);
        assertEquals(1600, f.warehouse.add(home, WATER, 2000), 1e-9, "500 del gobierno, 1000 del depósito y su límite");
        assertEquals(1500, reserved(WATER), 1e-9);
        assertEquals(100, amount(WATER), 1e-9);
        assertEquals(100, f.warehouse.takeUpTo(home, WATER, 800), 1e-9, "la industria no la toca");
        assertEquals(300, f.warehouse.takeForPeople(home, WATER, 300), 1e-9);
        assertEquals(1200, reserved(WATER), 1e-9);
    }

    private double reserved(String code) {
        return f.warehouse.open(home).ledger().reserved(code);
    }

    @Test
    void thePlayerChoosesHowMuchGoesFirstToTheReserve() {
        String food = "RES027";
        build(1, "CON45", 1);
        home.setPopulation(1000);
        long game = f.game.getId();
        service.change(game, 100, home.getId(), food, 100, true);
        double cycle = ReserveNeeds.perCycle(List.of(home), f.economy.catalog()).get(food);
        assertTrue(cycle > 0 && cycle * 3 < 1000, "la prueba necesita que el objetivo quepa: " + cycle);
        f.warehouse.add(home, food, cycle * 3 + 1);
        assertEquals(cycle * 3, reserved(food), 1e-6, "tres ciclos, si no se ha elegido otra cosa");
        assertEquals(1, amount(food), 1e-6);

        assertEquals(List.of(), service.goal(game, 100, home.getId(), food, ReserveGoal.FULL));
        f.warehouse.add(home, food, 10);
        assertEquals(cycle * 3 + 10, reserved(food), 1e-6);
        assertEquals(List.of(), service.goal(game, 100, home.getId(), food, ReserveGoal.NONE));
        f.warehouse.add(home, food, 10);
        assertEquals(11, amount(food), 1e-6);
        assertEquals(List.of(StorageService.BAD_GOAL), service.goal(game, 100, home.getId(), food, 7));
        assertEquals(List.of(StorageService.BAD_GOAL), service.goal(game, 100, home.getId(), "RES042", 3));
        assertEquals(List.of(StorageService.NO_RESERVE), service.goal(game, 100, home.getId(), STEEL, 0));
        assertEquals(List.of(StorageService.NOT_YOURS), service.goal(game, 200, home.getId(), food, 0));
    }

    @Test
    void aBuildingOnlySpendsTheReservesIfItsSheetSaysSo() {
        ColonyEconomy.Ingredient water = new ColonyEconomy.Ingredient(WATER, 5, true);
        f.warehouse.add(home, WATER, 50);
        ColonyStore store = f.warehouse.open(home);
        assertEquals(50, store.ledger().reserved(WATER), 1e-9, "todo a la del centro de gobierno");
        assertEquals(0, store.batchesWith(water, false), 1e-9);
        assertEquals(10, store.batchesWith(water, true), 1e-9);
        store.use(WATER, 20, false);
        assertEquals(50, store.ledger().reserved(WATER), 1e-9);
        store.use(WATER, 20, true);
        assertEquals(30, store.ledger().reserved(WATER), 1e-9);
        assertTrue(f.types.rows().stream().noneMatch(ConstructionType::isUsesReserves), "de partida, ninguno");
    }

    @Test
    void aBuildingThatUsesTheReservesWorksWithThem() {
        ConstructionType type = f.types.rows().stream().filter(t -> !t.isExtraction() && t.getKind()
                == ConstructionKind.PRODUCTION && f.economy.catalog().lines(t.getProductionBuilding()).stream()
                .anyMatch(l -> l.storedOutput() && l.ingredients().stream().filter(ColonyEconomy.Ingredient::stored)
                        .allMatch(i -> i.code().equals(WATER)) && l.ingredients().stream()
                        .anyMatch(i -> i.code().equals(WATER)))).findFirst().orElseThrow();
        buildings.save(new ColonyBuilding(home, 1, 1, type.getCode(), 1));
        f.warehouse.open(home).ledger().line(WATER).setReserved(400);
        for (int i = 0; i < 20; i++) {
            produce(600L * i);
        }
        assertEquals(400, reserved(WATER), 1e-9, type.getName() + " no la toca");
        type.setUsesReserves(true);
        assertTrue(f.flows.of(home, f.economy.catalog()).get(WATER).consumed() > 0, "la previsión cuenta con ella");
        for (int i = 20; i < 40; i++) {
            produce(600L * i);
        }
        assertTrue(reserved(WATER) < 400, "ahora sí");
    }

    @Test
    void theEnergyReserveCoversTheDeficit() {
        build(1, "CON44", 1);
        ColonyStore store = f.warehouse.open(home);
        assertEquals(1500, store.warehouse().energyReserve());
        store.settleEnergy(new EnergyBalance(1800, 0));
        assertEquals(1500, home.getEnergyReserve(), 1e-9);
        assertEquals(1.0, new EnergyBalance(10, 40).withReserve(30).coverage(), 1e-9);
        assertEquals(0.5, new EnergyBalance(10, 40).withReserve(10).coverage(), 1e-9);
        store.settleEnergy(new EnergyBalance(0, 40));
        assertEquals(1460, home.getEnergyReserve(), 1e-9);
        store.settleEnergy(new EnergyBalance(0, 5000));
        assertEquals(0, home.getEnergyReserve(), 1e-9);
    }

    @Test
    void theWarningTellsWhatWouldBeLost() {
        f.warehouse.open(home).ledger().increase(BROUGHT, 500);
        String text = StorageLoss.text(f.warehouse.open(home).lost(Map.of(BROUGHT, 620.0)), Map.of(BROUGHT, "Aluminio"));
        assertTrue(text.contains("120 de Aluminio"), text);
        assertEquals("", StorageLoss.text(f.warehouse.open(home).lost(Map.of(BROUGHT, 500.0)), Map.of()));
        assertEquals(0, amount(BROUGHT), 1e-9, "solo es una prueba");
        f.warehouse.open(home).lost(Map.of(STEEL, 1.0));
        assertFalse(f.stocks.rows().stream().anyMatch(s -> s.getResourceCode().equals(STEEL)), "ni crea líneas");
    }

    @Test
    void aFinishedStorageSaysHowMuchSpaceIsLeftToShare() {
        StorageLedger l = f.warehouse.open(home).ledger();
        assertEquals(" Hay 500 de espacio de Industrial sin repartir. Repártelo en Almacén.",
                StorageNotice.built(StorageSpace.INDUSTRIAL, l));
        assertEquals(" Su reserva se llena sola.", StorageNotice.built(StorageSpace.FOOD, l));
        assertTrue(StorageNotice.built(StorageSpace.ALL_TYPES, l).contains("cada tipo"));
        assertTrue(StorageNotice.built(StorageSpace.GENERAL, l).contains("espacio general"));
    }
}
