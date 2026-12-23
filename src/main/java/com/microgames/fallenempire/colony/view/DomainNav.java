package com.microgames.fallenempire.colony.view;

import java.util.List;

/**
 * Enlaces de la web de colonias (docs/web-colonias.md): la barra de arriba, con sus menús, y la barra vertical de la
 * izquierda. Cada enlace sabe si es la página que se está viendo. Un enlace sin dirección es una página que aún no
 * existe: se enseña apagado ("Próximamente"), para que la barra tenga ya su forma final. Al pasar una página de la
 * maqueta al juego, se le pone aquí su dirección. Puras.
 */
public final class DomainNav {

    /** Las páginas de una partida que se pueden marcar como la actual. */
    public enum Page {
        GAME, SUMMARY, COLONIES, DOMAIN, MAP, FLEETS, LOGISTICS, DIPLOMACY, LOG
    }

    /** Un enlace: texto, dirección dentro del juego (null = aún no existe) y si es la página actual. */
    public record Link(String label, String href, boolean active) {

        public boolean available() {
            return href != null;
        }
    }

    /** Un menú desplegable de la barra de arriba; active = la página actual es uno de sus enlaces. */
    public record Menu(String id, String label, boolean active, List<Link> links) {
    }

    /** Un grupo de la barra vertical, con su encabezado. */
    public record Group(String title, List<Link> links) {
    }

    /** Toda la navegación: el enlace de inicio, los menús de arriba y los grupos de la barra vertical. */
    public record Nav(Link home, List<Menu> menus, List<Group> side) {
    }

    private DomainNav() {
    }

    /**
     * La navegación de una partida, con la página actual marcada. domainName encabeza el grupo de lo que es de todo
     * el dominio (el nombre puede cambiar con las políticas del jugador).
     */
    public static Nav of(long gameId, Page current, String domainName) {
        String base = "/games/" + gameId;
        Link home = link("Inicio", base, Page.GAME, current);
        Link summary = link("Resumen", base + "/summary", Page.SUMMARY, current);
        Link colonies = link("Mis colonias", base + "/empire", Page.COLONIES, current);
        Link domain = link(domainName, base + "/domain", Page.DOMAIN, current);
        Link logistics = link("Logística", base + "/logistics", Page.LOGISTICS, current);
        Link log = link("Registro", base + "/log", Page.LOG, current);
        List<Menu> menus = List.of(
                menu("menu-colonias", "Colonias", List.of(summary, colonies, domain,
                        soon("Recursos"), soon("Construcciones"), log)),
                menu("menu-flotas", "Flotas", List.of(link("Mis flotas", base + "/fleets", Page.FLEETS, current),
                        soon("Astillero"), logistics)),
                menu("menu-diplomacia", "Diplomacia", List.of(soon("Facciones"),
                        link("Tratados y alianzas", base + "/diplomacy", Page.DIPLOMACY, current))),
                menu("menu-galaxia", "Galaxia", List.of(link("Mapa", base + "/map", Page.MAP, current),
                        soon("Sectores"), soon("Crónica del imperio"))));
        List<Group> side = List.of(
                new Group("Colonias", List.of(summary, colonies, domain, soon("Producción"),
                        soon("Almacenes"), soon("Población"), soon("Construcciones"))),
                new Group(domainName, List.of(soon("Investigación"), soon("Políticas"), soon("Comercio"), logistics,
                        log)));
        return new Nav(home, menus, side);
    }

    private static Link link(String label, String href, Page page, Page current) {
        return new Link(label, href, page == current);
    }

    private static Link soon(String label) {
        return new Link(label, null, false);
    }

    private static Menu menu(String id, String label, List<Link> links) {
        return new Menu(id, label, links.stream().anyMatch(Link::active), links);
    }
}
