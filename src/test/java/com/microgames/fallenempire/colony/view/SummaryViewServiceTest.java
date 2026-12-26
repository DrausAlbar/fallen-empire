package com.microgames.fallenempire.colony.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.diplomacy.rules.Relations;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.fleet.MapFleetShip;
import com.microgames.fallenempire.fleet.MapFleetShipRepository;
import com.microgames.fallenempire.logistics.LogisticsOrder;
import com.microgames.fallenempire.logistics.LogisticsOrderRepository;
import com.microgames.fallenempire.logistics.rules.LogisticsProblem;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.warfare.Encounter;
import com.microgames.fallenempire.warfare.EncounterRepository;
import com.microgames.fallenempire.warfare.rules.SiegeObjectives;

/** Página Resumen: combates, ataques en camino y asedios del dominio, y sus órdenes logísticas. */
class SummaryViewServiceTest {

    private final DomainViewFixture d = new DomainViewFixture();
    private final StarSystem anaHome = d.ana.getPlanet().getSystem();
    private final StarSystem bertoHome = d.berto.getPlanet().getSystem();

    private SummaryView.Page page(long user) {
        return page(user, DomainSides.SummarySection.COMBAT);
    }

    private SummaryView.Page page(long user, DomainSides.SummarySection section) {
        return d.summaries.page(ColonyFixture.GAME_ID, user, section).orElseThrow();
    }

    private MapFleet fleet(Colony owner, StarSystem at, String name, int ships) {
        MapFleet f = d.fleets.repository(MapFleetRepository.class)
                .save(new MapFleet(d.f.game, owner.getOwner(), at, name));
        d.fleetShips.repository(MapFleetShipRepository.class).save(new MapFleetShip(f, "CLS", ships));
        return f;
    }

    private static SummaryView.Datum datum(SummaryView.Alert a, String label) {
        return a.data().stream().filter(x -> x.label().equals(label)).findFirst().orElseThrow();
    }

    @Test
    void aQuietDomainHasNoAlertsAndTheSummaryIsTheCurrentPage() {
        SummaryView.Page p = page(DomainViewFixture.ANA);
        assertTrue(p.combat().alerts().isEmpty());
        assertTrue(p.combat().figures().isEmpty());
        assertEquals(0, p.combat().count());
        assertNull(p.trade(), "el comercio, solo en su sección");
        assertTrue(page(DomainViewFixture.ANA, DomainSides.SummarySection.TRADE).trade().orders().isEmpty());
        DomainNav.Link combat = p.frame().nav().side().get(0).links().get(1);
        assertTrue(combat.active());
        assertNull(combat.badge(), "sin sucesos, sin número");
        assertTrue(d.summaries.page(ColonyFixture.GAME_ID, 999, DomainSides.SummarySection.LOG).isEmpty(),
                "sin dominio, nada");
    }

    @Test
    void anOpenEncounterIsACombatWithTheEnemyAndItsShips() {
        fleet(d.ana, anaHome, "Primera", 3);
        fleet(d.berto, anaHome, "Invasores", 2);
        d.encounters.repository(EncounterRepository.class).save(new Encounter(d.f.game, anaHome, 0,
                d.ana.getOwner().getId() + "," + d.berto.getOwner().getId()));
        SummaryView.Alert a = page(DomainViewFixture.ANA).combat().alerts().get(0);
        assertEquals(SummaryView.DANGER, a.tone());
        assertEquals("Combate en " + anaHome.getName(), a.title());
        assertEquals("Primera (3 naves)", datum(a, "Tu flota:").value());
        SummaryView.Datum enemy = datum(a, "Contra:");
        assertTrue(enemy.rival());
        assertEquals("Berto (2 naves)", enemy.value());
        assertTrue(datum(a, "Fuerzas:").pending(), "la fuerza de cada bando aún no se calcula: hueco");
        assertTrue(a.where().endsWith("primera ronda"));
    }

    @Test
    void aHostileFleetHeadingToAColonySystemIsAnAttackOnTheWay() {
        MapFleet f = fleet(d.berto, bertoHome, "Corsarios", 4);
        f.startLeg(anaHome, 0, Long.MAX_VALUE / 4);
        SummaryView.Page p = page(DomainViewFixture.ANA);
        assertEquals(1, p.combat().count());
        assertEquals("1", p.frame().nav().side().get(0).links().get(1).badge().count(), "se avisa en la barra lateral");
        SummaryView.Alert a = p.combat().alerts().get(0);
        assertEquals(SummaryView.WARNING, a.tone());
        assertTrue(a.time().startsWith("Llega en "));
        assertTrue(a.where().contains(d.ana.getName()));
        assertEquals("4 naves", datum(a, "Fuerza:").value());
        assertTrue(datum(a, "Intención:").pending());
        assertEquals("Sin defensas en servicio", datum(a, "Defensas:").value());
        assertEquals(List.of(new ColoniesView.Figure("1", "ataque en camino")), p.combat().figures());

        d.relations = Relations.none();
        assertTrue(page(DomainViewFixture.ANA).combat().alerts().isEmpty(), "una flota no hostil no es un ataque");
    }

    @Test
    void aSiegeIsAnAlertForTheBesiegedAndForTheBesieger() {
        MapFleet f = fleet(d.berto, anaHome, "Bloqueo", 5);
        f.setSiege(SiegeObjectives.BLOCKADE, d.ana.getId());
        SummaryView.Alert onMe = page(DomainViewFixture.ANA).combat().alerts().get(0);
        assertEquals(SummaryView.DANGER, onMe.tone());
        assertEquals("Asedio a " + d.ana.getName(), onMe.title());
        assertEquals("Bloquear", datum(onMe, "Objetivo:").value());
        assertTrue(onMe.actions().get(0).href().endsWith("/colonies/" + d.ana.getId()));

        SummaryView.Alert mine = page(DomainViewFixture.BERTO).combat().alerts().get(0);
        assertEquals(SummaryView.INFO, mine.tone());
        assertEquals("Asedio tuyo", mine.kind());
        assertTrue(mine.where().startsWith("Colonia de Ana"));
    }

    @Test
    void logisticsOrdersShowTheirRouteFulfilmentAndReason() {
        MapFleet carrier = fleet(d.ana, anaHome, "Cargueros", 2);
        LogisticsOrderRepository repo = d.logistics.repository(LogisticsOrderRepository.class);
        LogisticsOrder half = repo.save(new LogisticsOrder(d.f.game, d.ana.getOwner(), d.ana, d.ana, "R01", 10, 0, 1,
                carrier));
        half.addDelivered(5);
        LogisticsOrder failing = repo.save(new LogisticsOrder(d.f.game, d.ana.getOwner(), d.ana, d.ana, "R01", 10, 0,
                1, null));
        failing.setStatus(LogisticsProblem.NO_GOODS);
        SummaryView.Trade t = page(DomainViewFixture.ANA, DomainSides.SummarySection.TRADE).trade();
        assertEquals(2, t.orders().size());
        SummaryView.RouteRow first = t.orders().get(0);
        assertEquals(50, first.percent());
        assertEquals("", first.tone());
        assertEquals("Dentro de " + anaHome.getName(), first.path());
        assertEquals("Cargueros", first.fleet());
        SummaryView.RouteRow second = t.orders().get(1);
        assertEquals(SummaryView.DANGER, second.tone());
        assertEquals(LogisticsProblem.NO_GOODS.getLabel(), second.reason());
        assertEquals("—", second.fleet());
        assertEquals(new ColoniesView.Figure("1", "flota de carga"), t.figures().get(0));
        assertEquals(new ColoniesView.Figure("2", "órdenes logísticas"), t.figures().get(1));
        assertEquals(new ColoniesView.Figure("25 %", "de cumplimiento medio"), t.figures().get(2));
    }

    @Test
    void piecesOfThePage() {
        assertEquals("primera ronda", SummaryViewService.rounds(0));
        assertEquals("ronda 14", SummaryViewService.rounds(14));
        assertEquals("Acaba de empezar", SummaryViewService.since(0));
        assertEquals("Desde hace 2 jornadas", SummaryViewService.since(7200));
        assertEquals("1 nave", SummaryViewService.ships(1));
        assertEquals("0 naves", SummaryViewService.ships(null));
        assertEquals("Vela → Kesra → Ilyra · 2 saltos",
                SummaryViewService.path(1, List.of(2L, 3L), Map.of(1L, "Vela", 2L, "Kesra", 3L, "Ilyra")));
        assertEquals("Sin ruta", SummaryViewService.path(1, List.of(), Map.of()));
        assertEquals(List.of(new ColoniesView.Figure("1", "combate en curso"),
                new ColoniesView.Figure("2", "asedios tuyos")), SummaryViewService.combatFigures(1, 0, 0, 2));
        assertFalse(SummaryViewService.allowedObjectives(
                com.microgames.fallenempire.warfare.SiegeOrders.protection(d.f.game)).isEmpty());
    }
}
