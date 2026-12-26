package com.microgames.fallenempire.colony.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.view.GalaxyViews;

/** Página de un sistema: sus planetas con dueño y colonia, los saltos a otros sistemas y lo que se ve sin visión. */
class SystemViewServiceTest {

    private final DomainViewFixture d = new DomainViewFixture();
    private final StarSystem home = d.ana.getPlanet().getSystem();

    private SystemView.Page page(long systemId) {
        return d.systems.page(ColonyFixture.GAME_ID, systemId, DomainViewFixture.ANA).orElseThrow();
    }

    @Test
    void aSystemInSightShowsItsPlanetsInOrderWithYourColonyToManage() {
        d.seen = Set.of(home.getId());
        SystemView.Page p = page(home.getId());
        assertTrue(p.visible());
        assertTrue(p.head().natal());
        assertEquals(1, p.head().myColonies());
        assertEquals("sistema", p.frame().place().kind());
        assertFalse(p.planets().isEmpty());
        SystemView.Body mine = p.planets().stream().filter(b -> b.colonyId() > 0).findFirst().orElseThrow();
        assertEquals(d.ana.getId(), mine.colonyId());
        assertEquals(SystemViewService.MINE, mine.owner());
        assertFalse(mine.numeral().startsWith(home.getName() + " "));
        assertFalse(p.jumps().isEmpty());
        assertTrue(p.jumps().stream().allMatch(j -> j.href().startsWith("/games/" + ColonyFixture.GAME_ID + "/systems/")));
    }

    @Test
    void withoutSightOnlyTheStarTheJumpsAndYourOwnFleetsShow() {
        StarSystem far = d.berto.getPlanet().getSystem();
        d.fleets.repository(MapFleetRepository.class).save(new MapFleet(d.f.game, d.berto.getOwner(), far, "Ajena"));
        d.fleets.repository(MapFleetRepository.class).save(new MapFleet(d.f.game, d.ana.getOwner(), far, "Mía"));
        SystemView.Page p = page(far.getId());
        assertFalse(p.visible());
        assertTrue(p.planets().isEmpty());
        assertTrue(p.facilities().isEmpty());
        assertEquals("", p.head().control());
        assertEquals(List.of("Mía"), p.fleets().stream().map(SystemView.FleetRow::name).toList());
    }

    @Test
    void aSystemOfAnotherGameOrWithoutDomainGivesNothing() {
        assertTrue(d.systems.page(ColonyFixture.GAME_ID, 999_999, DomainViewFixture.ANA).isEmpty());
        assertTrue(d.systems.page(ColonyFixture.GAME_ID, home.getId(), 999).isEmpty());
    }

    @Test
    void piecesOfThePage() {
        var source = new GalaxyViews.SourceView("RES002", "Hematita", "Rica", 2, "Minero");
        var a = new GalaxyViews.DistrictView(1, "Llanura", "Alta", 7, List.of("Templado"), List.of());
        var b = new GalaxyViews.DistrictView(2, "Montaña", "Baja", 3, List.of("Árido"), List.of(source));
        var c = new GalaxyViews.DistrictView(3, "Llanura", "Media", 5, List.of(), List.of(source));
        assertEquals(List.of("2 Llanura", "1 Montaña"), SystemViewService.districts(List.of(a, b, c)));
        assertEquals(List.of(new SystemView.Source("RES002", "Hematita · Rica ★★")), SystemViewService.sources(List.of(a, b, c)));
        assertEquals("/games/5/systems/9", SystemViewService.href(5, 9));
    }
}
