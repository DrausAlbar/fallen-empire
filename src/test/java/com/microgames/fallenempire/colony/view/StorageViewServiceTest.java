package com.microgames.fallenempire.colony.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.ColonyBuilding;
import com.microgames.fallenempire.colony.ColonyBuildingRepository;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.ColonyStock;
import com.microgames.fallenempire.colony.ColonyStockRepository;
import com.microgames.fallenempire.colony.rules.PopulationRules;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;

/** Página de almacenes: qué recursos se ven, su estado, el espacio de cada tipo y los que se pueden añadir. */
class StorageViewServiceTest {

    private static final String METAL = "RES063";
    /** Lo extrae una mina de la colonia natal. */
    private static final String HEMATITE = "RES002";
    private static final String CARBON = "RES012";

    private final DomainViewFixture x = new DomainViewFixture();
    private final StorageViewService service = new StorageViewService(x.f.colonies.repository(ColonyRepository.class),
            x.f.warehouse, x.f.economy, x.f.flows, x.f.catalog.economy.resources.repository(ResourceRepository.class),
            x.f.stops, x.expected);

    StorageViewServiceTest() {
        x.f.starter.founded(x.f.game, x.f.empires.rows().get(0), 0);
    }

    private StorageView.Page page() {
        return service.page(x.frames.owner(x.f.game.getId(), DomainViewFixture.ANA).orElseThrow(), x.ana.getId())
                .orElseThrow();
    }

    private static List<StorageView.Row> rows(StorageView.Page page) {
        return page.groups().stream().flatMap(g -> g.rows().stream()).toList();
    }

    @Test
    void itShowsWhatThereIsAndOffersTheRest() {
        StorageView.Page page = page();
        assertEquals(x.ana.getName(), page.colonyName());
        StorageView.Row metal = rows(page).stream().filter(r -> r.code().equals(METAL)).findFirst().orElseThrow();
        assertEquals(DomainText.number(Math.round(PopulationRules.START_METAL)), metal.amount());
        assertEquals("300", metal.limit());
        assertEquals("", metal.state());
        StorageView.Row ore = rows(page).stream().filter(r -> r.code().equals(HEMATITE)).findFirst().orElseThrow();
        assertEquals("+" + ore.flow().produced(), ore.flow().balance(), "se extrae y nadie la gasta");
        List<String> hidden = page.addable().stream().flatMap(a -> a.resources().stream())
                .map(StorageView.Option::code).toList();
        assertTrue(rows(page).stream().noneMatch(r -> hidden.contains(r.code())), "o se ve o se puede añadir");
        assertEquals(60, rows(page).size() + hidden.size());
        StorageView.Group first = page.groups().get(0);
        assertEquals("Infraestructura", first.name());
        assertEquals(List.of(), first.rows(), "solo reservas");
        assertEquals(List.of("Reserva de agua", "Energía"), first.reserves().stream().map(StorageView.Reserve::name)
                .toList(), "las del centro de gobierno");
        assertEquals("3 ciclos", first.reserves().get(0).goals().stream().filter(StorageView.Goal::chosen).findFirst()
                .orElseThrow().label());
        assertTrue(first.reserves().get(1).goals().isEmpty(), "la energía no se elige");
        assertTrue(page.groups().stream().filter(g -> g.name().equals("Líquidos")).findFirst().orElseThrow().rows()
                .stream().anyMatch(r -> r.name().equals("Agua")), "el agua del almacén, con los líquidos");
        assertTrue(page.groups().stream().skip(1).allMatch(g -> g.reserves().isEmpty()));
        assertEquals(null, page.general());
    }

    @Test
    void aFullResourceIsMarked() {
        x.f.warehouse.add(x.ana, METAL, 5000);
        StorageView.Page page = page();
        StorageView.Row metal = rows(page).stream().filter(r -> r.code().equals(METAL)).findFirst().orElseThrow();
        assertEquals("peligro", metal.state());
        assertEquals(100, metal.percent());
        assertTrue(page.full() >= 1);
    }

    @Test
    void theRowSaysWhichBuildingsItStops() {
        StorageView.Row before = rows(page()).stream().filter(r -> r.code().equals(HEMATITE)).findFirst().orElseThrow();
        assertEquals("100", before.limit());
        assertEquals("", before.stops(), "su depósito aún está vacío");
        x.f.warehouse.add(x.ana, HEMATITE, 5000);
        StorageView.Row full = rows(page()).stream().filter(r -> r.code().equals(HEMATITE)).findFirst().orElseThrow();
        assertTrue(full.stops().startsWith("Sin espacio, parados: "), full.stops());
        assertEquals("peligro", full.state());
    }

    @Test
    void aRemovedResourceIsNotShownUntilThereIsSomeAgain() {
        StorageView.Row unused = rows(page()).stream().filter(StorageView.Row::removable).findFirst()
                .orElseThrow(() -> new AssertionError("una receta de la granja que no se usa"));
        assertEquals("0", unused.amount());
        assertTrue(rows(page()).stream().filter(r -> r.code().equals(HEMATITE)).noneMatch(StorageView.Row::removable),
                "se extrae");
        x.f.stocks.repository(ColonyStockRepository.class).save(new ColonyStock(x.ana, unused.code())).setUnlisted(true);
        assertTrue(rows(page()).stream().noneMatch(r -> r.code().equals(unused.code())));
        assertTrue(page().addable().stream().flatMap(a -> a.resources().stream())
                .anyMatch(o -> o.code().equals(unused.code())), "se puede volver a añadir");
        x.f.warehouse.add(x.ana, unused.code(), 3);
        assertTrue(rows(page()).stream().anyMatch(r -> r.code().equals(unused.code())), "si llega algo, sale");
    }

    @Test
    void theNewDepotsShowTheirReserves() {
        x.f.buildings.repository(ColonyBuildingRepository.class).save(new ColonyBuilding(x.ana, 0, 5, "CON45", 1));
        x.f.buildings.repository(ColonyBuildingRepository.class).save(new ColonyBuilding(x.ana, 0, 6, "CON46", 2));
        x.f.warehouse.add(x.ana, "RES027", 100);
        List<StorageView.Reserve> reserves = page().groups().get(0).reserves();
        assertEquals(List.of("Reserva de agua", "Reserva de alimentos", "Combustible (reserva)",
                "Combustible espacial (reserva)", "Energía"), reserves.stream().map(StorageView.Reserve::name).toList());
        assertEquals(List.of("1000", "1000", "1000"), reserves.subList(1, 4).stream().map(r -> r.space().capacity())
                .toList());
        assertTrue(reserves.get(1).eta().startsWith("da para "), reserves.get(1).eta());
    }

    @Test
    void aTypeOffersToShareWhileItHasFreeSpace() {
        StorageView.Group industry = page().groups().stream().filter(g -> g.name().equals("Industrial")).findFirst()
                .orElseThrow();
        assertTrue(industry.shareable());
        x.f.warehouse.open(x.ana).ledger().increase(METAL, 5000);
        StorageView.Group full = page().groups().stream().filter(g -> g.name().equals("Industrial")).findFirst()
                .orElseThrow();
        assertEquals(false, full.shareable());
    }

    @Test
    void theColonyOfAnotherPlayerIsNotShown() {
        assertTrue(service.page(x.frames.owner(x.f.game.getId(), DomainViewFixture.ANA).orElseThrow(),
                x.berto.getId()).isEmpty());
    }

    @Test
    void theTotalAddsTheColoniesAndSaysWhereEachThingIs() {
        StorageTotalViewService totals = new StorageTotalViewService(x.f.colonies.repository(ColonyRepository.class),
                x.f.warehouse, x.f.economy, x.f.flows, x.f.catalog.economy.resources.repository(ResourceRepository.class));
        x.f.warehouse.add(x.ana, METAL, 5000);
        StorageView.Total total = totals.page(x.frames.owner(x.f.game.getId(), DomainViewFixture.ANA).orElseThrow());
        assertEquals(List.of(x.ana.getName()), total.stores().stream().map(StorageView.ColonyRow::name).toList());
        assertEquals(1, total.stores().get(0).full());
        List<StorageView.TotalRow> rows = total.groups().stream().flatMap(g -> g.rows().stream()).toList();
        StorageView.TotalRow metal = rows.stream().filter(r -> r.code().equals(METAL)).findFirst().orElseThrow();
        assertTrue(rows.stream().noneMatch(r -> r.name().equals("Agua")), "solo sale en el almacén de la colonia");
        assertEquals(metal.amount(), metal.where().get(0).amount());
        assertTrue(metal.where().get(0).full());
        assertTrue(rows.stream().noneMatch(r -> r.where().isEmpty()), "solo lo que hay");
    }

    @Test
    void theTimeToFillOrToRunOut() {
        assertEquals("", StorageViewService.eta(10, 10, 0, 600));
        assertEquals("lleno", StorageViewService.eta(10, 0, 5, 600));
        assertTrue(StorageViewService.eta(10, 10, 5, 600).startsWith("lleno en "));
        assertTrue(StorageViewService.eta(10, 10, -5, 600).startsWith("se agota en "));
        assertEquals("", StorageViewService.eta(0, 10, -5, 600), CARBON);
    }
}
