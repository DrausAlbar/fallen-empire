package com.microgames.fallenempire.colony.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/** Barra de arriba de la web de colonias: la página actual marcada, enlaces de la partida y páginas aún sin hacer. */
class DomainNavTest {

    private static final List<DomainNav.Group> SIDE = List.of(new DomainNav.Group("Aquí", List.of()));

    private final DomainNav.Nav nav = DomainNav.of(7, DomainNav.Page.COLONIES, "Dominio", SIDE);

    /** Los enlaces de los menús (los directos de arriba, aparte). */
    private Stream<DomainNav.Link> allLinks() {
        return nav.menus().stream().flatMap(m -> m.links().stream());
    }

    private DomainNav.Menu menu(DomainNav.Nav n, String label) {
        return n.menus().stream().filter(m -> m.label().equals(label)).findFirst().orElseThrow();
    }

    private static List<String> labels(DomainNav.Menu m) {
        return m.links().stream().map(DomainNav.Link::label).toList();
    }

    @Test
    void theTopBarHasDirectLinksAndMenus() {
        assertEquals(List.of("Resumen", "Dominio", "Recursos", "Flotas", "Diplomacia", "Galaxia"),
                nav.menus().stream().map(DomainNav.Menu::label).toList());
        assertEquals("/games/7/summary", menu(nav, "Resumen").href());
        assertEquals("/games/7/fleets", menu(nav, "Flotas").href());
        assertEquals("/games/7/map", menu(nav, "Galaxia").href());
        assertEquals(List.of("Colonias", "Sistemas", "Sectores"), labels(menu(nav, "Dominio")));
        assertEquals(List.of("Inventario", "Logística"), labels(menu(nav, "Recursos")));
        assertEquals(List.of("Alianza", "Facción", "Contactos", "Mensajes"), labels(menu(nav, "Diplomacia")));
        assertTrue(nav.menus().stream().allMatch(m -> m.direct() == m.links().isEmpty()));
    }

    @Test
    void theCurrentPageIsMarkedInItsMenuAndTheSideBarIsTheGivenOne() {
        assertEquals(List.of("Dominio"), nav.menus().stream().filter(DomainNav.Menu::active)
                .map(DomainNav.Menu::label).toList());
        assertTrue(allLinks().filter(DomainNav.Link::active).allMatch(l -> l.href().equals("/games/7/empire")));
        assertEquals(SIDE, nav.side());
        for (DomainNav.Page page : DomainNav.Page.values()) {
            assertEquals(1, DomainNav.of(7, page, "Dominio", List.of()).menus().stream().filter(DomainNav.Menu::active).count(),
                    page + " está en una sola entrada de arriba");
        }
    }

    @Test
    void everyLinkStaysInsideTheGameAndPagesNotMadeYetHaveNoAddress() {
        assertTrue(allLinks().filter(DomainNav.Link::available).allMatch(l -> l.href().startsWith("/games/7")));
        DomainNav.Link faction = menu(nav, "Diplomacia").links().get(1);
        assertNull(faction.href());
        assertFalse(faction.available());
    }

    @Test
    void theDomainNameHeadsItsMenu() {
        DomainNav.Nav other = DomainNav.of(7, DomainNav.Page.SECTORS, "Hegemonía", List.of());
        assertTrue(menu(other, "Hegemonía").active());
    }
}
