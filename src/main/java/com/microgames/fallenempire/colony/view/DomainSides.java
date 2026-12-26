package com.microgames.fallenempire.colony.view;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import org.springframework.stereotype.Service;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.ColonyStocks;
import com.microgames.fallenempire.colony.view.DomainNav.Badge;
import com.microgames.fallenempire.colony.view.DomainNav.Group;
import com.microgames.fallenempire.colony.view.DomainNav.Link;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.map.Sector;
import com.microgames.fallenempire.map.StarSystem;

/**
 * La barra lateral de la web de colonias (docs/web-colonias.md): enlaza lo relacionado con el lugar que se está viendo.
 * Cada contexto (resumen, dominio, colonia, sistema, recursos, flotas, diplomacia) tiene su función, que da sus grupos;
 * {@link DomainFrameService} los pone en el marco. Las secciones de una página son enlaces de aquí, cada una con su
 * dirección.
 */
@Service
public class DomainSides {

    /** Las secciones del Resumen, con su trozo de dirección (el registro es la primera: sin trozo). */
    public enum SummarySection {
        LOG("Registro", ""), COMBAT("Combates y ataques", "combat"), TRADE("Comercio y rutas", "trade"),
        SECTORS("Sectores", "sectors");

        private final String label;
        private final String path;

        SummarySection(String label, String path) {
            this.label = label;
            this.path = path;
        }

        /** La sección de una dirección (vacía: el registro), o vacío si no existe. */
        public static Optional<SummarySection> of(String path) {
            return Arrays.stream(values()).filter(s -> s.path.equals(path)).findFirst();
        }

        private String suffix() {
            return path.isEmpty() ? "" : "/" + path;
        }
    }

    /** Las páginas de una colonia. */
    public enum ColonySection {
        PLANET, STORAGE, LOGISTICS, TRADE
    }

    /** Las páginas de la diplomacia. */
    public enum DiplomacySection {
        ALLIANCE, TREATIES
    }

    private final ColonyRepository colonies;
    private final MapFleetRepository fleets;

    public DomainSides(ColonyRepository colonies, MapFleetRepository fleets) {
        this.colonies = colonies;
        this.fleets = fleets;
    }

    /** Resumen: sus secciones, con los sucesos sin ver y los combates y ataques abiertos. */
    public List<Group> summary(DomainFrameService.Owner o, SummarySection current, long unseen, int combats) {
        List<Link> links = new ArrayList<>();
        for (SummarySection s : SummarySection.values()) {
            Badge badge = switch (s) {
                case LOG -> Badge.of(unseen, SummaryView.INFO, "suceso nuevo", "sucesos nuevos");
                case COMBAT -> Badge.of(combats, SummaryView.DANGER, "suceso", "sucesos");
                default -> null;
            };
            links.add(new Link(s.label, base(o) + "/summary" + s.suffix(), s == current, badge));
        }
        return List.of(new Group("Resumen", links));
    }

    /** Colonias, Sistemas o Sectores ({@code current}): las tres páginas y la lista de lo que enseña la actual. */
    public List<Group> domain(DomainFrameService.Owner o, DomainNav.Page current) {
        String base = base(o);
        Group pages = new Group(DomainFrameService.domainName(o.empire()), List.of(
                new Link("Colonias", base + "/empire", current == DomainNav.Page.COLONIES),
                new Link("Sistemas", base + "/systems", current == DomainNav.Page.SYSTEMS),
                new Link("Sectores", base + "/domain", current == DomainNav.Page.SECTORS),
                Link.soon("Investigación"), Link.soon("Políticas")));
        Group list = switch (current) {
            case SYSTEMS -> systems(o, null);
            case SECTORS -> sectors(o);
            default -> colonies(o, null, ColonySection.PLANET);
        };
        return List.of(pages, list);
    }

    /**
     * Una colonia: su planeta, su almacén (con cuántos recursos faltan o no caben, {@code stopped}), su logística, su comercio, su
     * astillero (si tiene) y su sistema; el inventario de todo el dominio; y las demás colonias.
     */
    public List<Group> colony(DomainFrameService.Owner o, Colony c, ColonySection current, boolean shipyard,
                              int stopped) {
        List<Link> links = new ArrayList<>();
        links.add(new Link(c.getPlanet().isMoon() ? "Luna" : "Planeta", href(o, c, ColonySection.PLANET),
                current == ColonySection.PLANET));
        links.add(new Link("Almacén", href(o, c, ColonySection.STORAGE), current == ColonySection.STORAGE,
                Badge.of(stopped, SummaryView.WARNING, "recurso que falta o no cabe", "recursos que faltan o no caben")));
        links.add(new Link("Logística", href(o, c, ColonySection.LOGISTICS), current == ColonySection.LOGISTICS));
        links.add(new Link("Comercio", href(o, c, ColonySection.TRADE), current == ColonySection.TRADE));
        if (shipyard) {
            links.add(new Link("Astillero", href(o, c, ColonySection.PLANET) + "#co-shipyard", false));
        }
        links.add(systemLink(o, c.getPlanet().getSystem(), "Sistema ", false));
        links.add(Link.soon("Producción"));
        links.add(Link.soon("Población"));
        links.add(Link.soon("Construcciones"));
        return List.of(new Group(c.getName(), links), new Group(DomainFrameService.domainName(o.empire()),
                List.of(inventory(o, false))), colonies(o, c, current));
    }

    /** Un sistema: las colonias del jugador en él y sus demás sistemas (si no tiene colonias en él, va aparte). */
    public List<Group> system(DomainFrameService.Owner o, StarSystem current) {
        List<Colony> here = mine(o).stream().filter(c -> systemOf(c).getId().equals(current.getId())).toList();
        List<Group> out = new ArrayList<>();
        if (here.isEmpty()) {
            out.add(new Group("Sistema", List.of(systemLink(o, current, "", true))));
        } else {
            out.add(new Group("Colonias en " + current.getName(), here.stream()
                    .map(c -> new Link(c.getName(), href(o, c, ColonySection.PLANET), false)).toList()));
        }
        out.add(systems(o, current));
        return out;
    }

    /** Inventario o Logística de todo el dominio ({@code current}) y lo mismo de cada colonia. */
    public List<Group> resources(DomainFrameService.Owner o, DomainNav.Page current) {
        boolean storage = current == DomainNav.Page.STORAGE;
        Group pages = new Group("Recursos", List.of(
                inventory(o, storage),
                new Link("Logística", base(o) + "/logistics", !storage),
                new Link("Comercio", base(o) + "/trade", false), Link.soon("Producción")));
        return List.of(pages, colonies(o, null, storage ? ColonySection.STORAGE : ColonySection.LOGISTICS));
    }

    /** Flotas: cada una lleva a su tarjeta en la página. */
    public List<Group> fleets(DomainFrameService.Owner o) {
        String page = base(o) + "/fleets";
        return List.of(new Group("Flotas", List.of(new Link("Todas las flotas", page, true))),
                new Group("Tus flotas", fleets.findByOwnerIdOrderById(o.player().getId()).stream()
                        .map(f -> new Link(f.getName(), page + "#fleet-" + f.getId(), false)).toList()));
    }

    /** Diplomacia, con las invitaciones a una alianza y los tratados propuestos que esperan respuesta. */
    public List<Group> diplomacy(DomainFrameService.Owner o, DiplomacySection current, int invites, int proposals) {
        String page = base(o) + "/diplomacy";
        return List.of(new Group("Diplomacia", List.of(
                new Link("Alianza", page, current == DiplomacySection.ALLIANCE,
                        Badge.of(invites, SummaryView.INFO, "invitación", "invitaciones")),
                new Link("Tratados", page + "/treaties", current == DiplomacySection.TREATIES,
                        Badge.of(proposals, SummaryView.INFO, "propuesta", "propuestas")),
                Link.soon("Facción"), Link.soon("Contactos"), Link.soon("Mensajes"))));
    }

    // ---------- Listas del jugador ----------

    /**
     * Las colonias del jugador, cada una hacia su página de esa sección; {@code current}: la que se ve, o null. En los
     * almacenes y el comercio no salen las lunas: comparten los de su planeta.
     */
    private Group colonies(DomainFrameService.Owner o, Colony current, ColonySection section) {
        return new Group("Tus colonias", mine(o).stream()
                .filter(c -> c.getParent() == null || section != ColonySection.STORAGE && section != ColonySection.TRADE)
                .map(c -> new Link(c.getName(), href(o, c, section),
                        current != null && c.getId().equals(current.getId()))).toList());
    }

    /** Los sistemas con colonias del jugador, en el orden en que llegó; {@code current}: el que se ve, o null. */
    private Group systems(DomainFrameService.Owner o, StarSystem current) {
        return new Group("Tus sistemas", distinct(o, DomainSides::systemOf, StarSystem::getId).stream()
                .map(s -> systemLink(o, s, "", current != null && s.getId().equals(current.getId()))).toList());
    }

    /** Los sectores con colonias del jugador: cada uno lleva a su bloque de la página Sectores. */
    private Group sectors(DomainFrameService.Owner o) {
        return new Group("Tus sectores", distinct(o, c -> systemOf(c).getSector(), Sector::getId).stream()
                .map(s -> new Link(s.getName(), base(o) + "/domain#sector-" + s.getId(), false)).toList());
    }

    /** Los lugares de las colonias del jugador, sin repetir y en el orden en que las fundó. */
    private <T> List<T> distinct(DomainFrameService.Owner o, Function<Colony, T> place, Function<T, Long> id) {
        Map<Long, T> out = new LinkedHashMap<>();
        mine(o).stream().map(place).forEach(p -> out.putIfAbsent(id.apply(p), p));
        return List.copyOf(out.values());
    }

    private List<Colony> mine(DomainFrameService.Owner o) {
        return colonies.findByOwnerIdOrderById(o.player().getId());
    }

    // ---------- Direcciones ----------

    private static String base(DomainFrameService.Owner o) {
        return "/games/" + o.game().getId();
    }

    /** Página de una colonia; el almacén y el comercio de una luna son los de su planeta. */
    private static String href(DomainFrameService.Owner o, Colony c, ColonySection section) {
        String planet = base(o) + "/colonies/" + c.getId();
        return switch (section) {
            case PLANET -> planet;
            case LOGISTICS -> planet + "/logistics";
            case STORAGE -> base(o) + "/storage/" + ColonyStocks.warehouseOf(c).getId();
            case TRADE -> base(o) + "/trade/" + ColonyStocks.warehouseOf(c).getId();
        };
    }

    /** Lo guardado en todas las colonias. */
    private static Link inventory(DomainFrameService.Owner o, boolean active) {
        return new Link("Inventario", base(o) + "/storage", active);
    }

    private static Link systemLink(DomainFrameService.Owner o, StarSystem s, String prefix, boolean active) {
        return new Link(prefix + s.getName(), base(o) + "/systems/" + s.getId(), active);
    }

    private static StarSystem systemOf(Colony c) {
        return c.getPlanet().getSystem();
    }
}
