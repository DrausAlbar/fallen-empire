package com.microgames.fallenempire.colony.view;

import java.util.List;

/**
 * Enlaces de la web de colonias (docs/web-colonias.md): la barra de arriba, con sus menús, igual en todas las páginas, y
 * la barra lateral, que depende del lugar que se ve ({@link DomainSides}). Cada enlace sabe si es la página que se está
 * viendo. Un enlace sin dirección es una página que aún no existe: se enseña apagado ("Próximamente"), para que la
 * barra tenga ya su forma final. Puras.
 */
public final class DomainNav {

    /** Las entradas de la barra de arriba que se pueden marcar como la actual (una colonia está en Colonias…). */
    public enum Page {
        SUMMARY, COLONIES, SYSTEMS, SECTORS, STORAGE, LOGISTICS, FLEETS, DIPLOMACY, MAP
    }

    /** Un número de aviso junto a un enlace: cuántos, su tono (clase CSS) y qué son. */
    public record Badge(String count, String tone, String label) {

        /** El aviso de n cosas, o null si no hay ninguna. */
        static Badge of(long n, String tone, String singular, String plural) {
            return n <= 0 ? null : new Badge(DomainText.number(n), tone, DomainText.count(n, singular, plural));
        }
    }

    /**
     * Un enlace: texto, dirección dentro del juego (null = aún no existe), si es la página actual y su número de aviso
     * (null = ninguno).
     */
    public record Link(String label, String href, boolean active, Badge badge) {

        Link(String label, String href, boolean active) {
            this(label, href, active, null);
        }

        /** Una página que aún no existe. */
        static Link soon(String label) {
            return new Link(label, null, false);
        }

        public boolean available() {
            return href != null;
        }
    }

    /**
     * Una entrada de la barra de arriba: un enlace directo ({@code href}) o un menú desplegable ({@code links}, con
     * {@code href} null). active = la página actual es ella o uno de sus enlaces.
     */
    public record Menu(String id, String label, boolean active, String href, List<Link> links) {

        public boolean direct() {
            return href != null;
        }
    }

    /** Un grupo de la barra lateral, con su encabezado. */
    public record Group(String title, List<Link> links) {
    }

    /** Toda la navegación: las entradas de la barra de arriba y los grupos de la barra lateral. */
    public record Nav(List<Menu> menus, List<Group> side) {
    }

    private DomainNav() {
    }

    /**
     * La navegación de una partida, con la página actual marcada, y la barra lateral de donde se está (vacía si no
     * lleva). domainName es el menú de lo que tiene el jugador (el nombre puede cambiar con sus políticas).
     */
    public static Nav of(long gameId, Page current, String domainName, List<Group> side) {
        String base = "/games/" + gameId;
        Link colonies = link("Colonias", base + "/empire", Page.COLONIES, current);
        Link systems = link("Sistemas", base + "/systems", Page.SYSTEMS, current);
        Link sectors = link("Sectores", base + "/domain", Page.SECTORS, current);
        Link storage = link("Inventario", base + "/storage", Page.STORAGE, current);
        Link logistics = link("Logística", base + "/logistics", Page.LOGISTICS, current);
        List<Menu> menus = List.of(
                direct("menu-resumen", link("Resumen", base + "/summary", Page.SUMMARY, current)),
                menu("menu-dominio", domainName, List.of(colonies, systems, sectors)),
                menu("menu-recursos", "Recursos", List.of(storage, logistics)),
                direct("menu-flotas", link("Flotas", base + "/fleets", Page.FLEETS, current)),
                menu("menu-diplomacia", "Diplomacia", List.of(
                        link("Alianza", base + "/diplomacy", Page.DIPLOMACY, current), Link.soon("Facción"),
                        Link.soon("Contactos"), Link.soon("Mensajes"))),
                direct("menu-galaxia", link("Galaxia", base + "/map", Page.MAP, current)));
        return new Nav(menus, side);
    }

    private static Link link(String label, String href, Page page, Page current) {
        return new Link(label, href, page == current);
    }

    private static Menu direct(String id, Link l) {
        return new Menu(id, l.label(), l.active(), l.href(), List.of());
    }

    private static Menu menu(String id, String label, List<Link> links) {
        return new Menu(id, label, links.stream().anyMatch(Link::active), null, links);
    }
}
