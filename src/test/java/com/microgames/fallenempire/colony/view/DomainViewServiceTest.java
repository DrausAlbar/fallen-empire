package com.microgames.fallenempire.colony.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.map.StarSystem;

/** Página Dominio: los sectores con colonias, sus sistemas y lo que de ellos se ve, con el poder político. */
class DomainViewServiceTest {

    private final DomainViewFixture d = new DomainViewFixture();
    private final StarSystem home = d.ana.getPlanet().getSystem();

    @Test
    void theOwnerSeesTheSectorOfHisColoniesWithAllItsSystems() {
        var page = d.domains.page(ColonyFixture.GAME_ID, DomainViewFixture.ANA).orElseThrow();
        assertEquals(1, page.sectors().size());
        var sector = page.sectors().get(0);
        assertEquals(home.getSector().getId(), sector.id());
        long systems = d.f.systems.rows().stream()
                .filter(s -> s.getSector().getId().equals(home.getSector().getId())).count();
        assertEquals(systems, sector.systems().size());
        assertTrue(page.frame().nav().menus().stream().flatMap(m -> m.links().stream())
                .filter(DomainNav.Link::active).allMatch(l -> l.href().endsWith("/domain")));
        assertEquals(100, sector.powerPercent());
        assertTrue(page.maxSolar() >= 100);
    }

    @Test
    void onlyTheSystemsInSightShowTheirPlanetsAndOwners() {
        d.seen = Set.of(home.getId());
        var sector = d.domains.page(ColonyFixture.GAME_ID, DomainViewFixture.ANA).orElseThrow().sectors().get(0);
        var row = sector.systems().stream().filter(s -> s.id() == home.getId()).findFirst().orElseThrow();
        assertTrue(row.visible());
        var mine = row.planets().stream().filter(p -> p.owner().equals(DomainViewService.MINE)).toList();
        assertEquals(1, mine.size());
        assertEquals(d.ana.getName(), mine.get(0).ownerName());
        assertFalse(mine.get(0).numeral().startsWith(home.getName()));
        assertTrue(sector.systems().stream().filter(s -> s.id() != home.getId())
                .allMatch(s -> !s.visible() && s.planets().isEmpty() && s.control().isEmpty()));
    }

    @Test
    void theSystemsPageListsOnlyTheOnesWithOwnColonies() {
        d.seen = Set.of(home.getId());
        var page = d.domains.systems(ColonyFixture.GAME_ID, DomainViewFixture.ANA).orElseThrow();
        assertEquals(1, page.systems().size());
        assertEquals(home.getId(), page.systems().get(0).system().id());
        assertEquals("Sector " + home.getSector().getName(), page.systems().get(0).sector());
        assertEquals("1", page.figures().get(0).value());
        assertTrue(d.domains.systems(ColonyFixture.GAME_ID, 999).isEmpty());
    }

    @Test
    void whoeverHasNoDomainGetsNothing() {
        assertTrue(d.domains.page(ColonyFixture.GAME_ID, 999).isEmpty());
    }

    @Test
    void piecesOfThePage() {
        assertEquals("III", DomainViewService.numeral("Vela III", "Vela"));
        assertEquals("Vela", DomainViewService.numeral("Vela", "Vela"));
        assertEquals("Otra I", DomainViewService.numeral("Otra I", "Vela"));
        assertEquals(25, DomainViewService.percent(1, 4));
        assertEquals(0, DomainViewService.percent(3, 0));
        assertEquals(100, DomainViewService.percent(5, 4));
        assertEquals("sector dominado", DomainViewService.figures(1, 4, 2, 1).get(3).label());
    }

    @Test
    void planetDrawingsGrowWithTheirSizeAndGiantsAreAlwaysTheLargest() {
        assertEquals(AstroVisuals.MIN_SCALE, AstroVisuals.scale("PLA01", 0, 5));
        assertEquals(AstroVisuals.MAX_SCALE, AstroVisuals.scale("PLA01", 4, 5));
        assertTrue(AstroVisuals.scale("PLA01", 2, 5) > AstroVisuals.MIN_SCALE);
        assertEquals(AstroVisuals.MAX_SCALE, AstroVisuals.scale("PLA07", 0, 5));
        assertEquals(AstroVisuals.MAX_SCALE, AstroVisuals.scale("PLA01", -1, 1));
        assertTrue(AstroVisuals.isBelt("PLA08"));
    }
}
