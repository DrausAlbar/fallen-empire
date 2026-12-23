package com.microgames.fallenempire.colony.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/** Navegación de la web de colonias: la página actual marcada, enlaces de la partida y páginas aún sin hacer. */
class DomainNavTest {

    private final DomainNav.Nav nav = DomainNav.of(7, DomainNav.Page.COLONIES, "Dominio");

    private Stream<DomainNav.Link> allLinks() {
        return Stream.concat(Stream.concat(Stream.of(nav.home()), nav.menus().stream().flatMap(m -> m.links().stream())),
                nav.side().stream().flatMap(g -> g.links().stream()));
    }

    @Test
    void theCurrentPageIsMarkedInItsMenuAndInTheSideBar() {
        List<DomainNav.Menu> active = nav.menus().stream().filter(DomainNav.Menu::active).toList();
        assertEquals(1, active.size());
        assertEquals("Colonias", active.get(0).label());
        assertTrue(allLinks().filter(DomainNav.Link::active).allMatch(l -> l.href().equals("/games/7/empire")));
        assertTrue(nav.side().get(0).links().stream().anyMatch(DomainNav.Link::active));
        assertFalse(nav.home().active());
    }

    @Test
    void everyLinkStaysInsideTheGameAndPagesNotMadeYetHaveNoAddress() {
        assertTrue(allLinks().filter(DomainNav.Link::available).allMatch(l -> l.href().startsWith("/games/7")));
        DomainNav.Link production = nav.side().get(0).links().get(3);
        assertEquals("Producción", production.label());
        assertNull(production.href());
        assertFalse(production.available());
    }

    @Test
    void theSummaryHasItsPageAndHeadsTheColoniesGroup() {
        DomainNav.Link summary = nav.side().get(0).links().get(0);
        assertEquals("Resumen", summary.label());
        assertEquals("/games/7/summary", summary.href());
        assertFalse(summary.active());
        DomainNav.Nav onSummary = DomainNav.of(7, DomainNav.Page.SUMMARY, "Dominio");
        assertTrue(onSummary.side().get(0).links().get(0).active());
        assertEquals("Colonias", onSummary.menus().stream().filter(DomainNav.Menu::active).findFirst().orElseThrow()
                .label());
    }

    @Test
    void theDomainNameHeadsItsGroup() {
        DomainNav.Nav other = DomainNav.of(7, DomainNav.Page.MAP, "Hegemonía");
        assertTrue(other.side().stream().anyMatch(g -> g.title().equals("Hegemonía")));
        assertEquals("Galaxia", other.menus().stream().filter(DomainNav.Menu::active).findFirst().orElseThrow()
                .label());
    }
}
