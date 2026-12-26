package com.microgames.fallenempire.colony.view;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.rules.Workforce;
import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.SystemBase;
import com.microgames.fallenempire.colony.SystemBaseRepository;
import com.microgames.fallenempire.fleet.MapFleet;
import com.microgames.fallenempire.fleet.MapFleetRepository;
import com.microgames.fallenempire.fleet.MapFleetShip;
import com.microgames.fallenempire.fleet.MapFleetShipRepository;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.map.Hyperlane;
import com.microgames.fallenempire.map.HyperlaneRepository;
import com.microgames.fallenempire.map.MapControl;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.PlanetRepository;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.PlanetSize;
import com.microgames.fallenempire.map.view.GalaxyViewService;
import com.microgames.fallenempire.map.view.GalaxyViews;
import com.microgames.fallenempire.warfare.ColonyDefenses;
import com.microgames.fallenempire.warfare.Encounter;
import com.microgames.fallenempire.warfare.EncounterRepository;

/**
 * Página de un sistema ({@link SystemView}): la gestión de lo que el jugador tiene en él. Los planetas, distritos,
 * yacimientos y lunas salen del detalle del mapa ({@link GalaxyViewService}, que ya decide la visión); aquí se les
 * añade el dibujo, el dueño y la colonia. Flotas: las tuyas siempre; las ajenas, con visión. Cada pieza en su función;
 * {@link #page} las junta.
 */
@Service
public class SystemViewService {

    static final String MINE = DomainViewService.MINE;
    static final String OTHER = DomainViewService.OTHER;
    static final String UNKNOWN_OWNER = "otro jugador";

    private final DomainFrameService frames;
    private final StarSystemRepository systems;
    private final PlanetRepository planets;
    private final HyperlaneRepository lanes;
    private final ColonyRepository colonies;
    private final MapFleetRepository fleets;
    private final MapFleetShipRepository ships;
    private final EncounterRepository encounters;
    private final SystemBaseRepository bases;
    private final ColonyDefenses defenses;
    private final PlaceCatalogLoader catalogs;
    private final MapControl control;
    private final GalaxyViewService details;
    private final DomainSides sides;

    public SystemViewService(DomainFrameService frames, StarSystemRepository systems, PlanetRepository planets,
                             HyperlaneRepository lanes, ColonyRepository colonies, MapFleetRepository fleets,
                             MapFleetShipRepository ships, EncounterRepository encounters, SystemBaseRepository bases,
                             ColonyDefenses defenses, PlaceCatalogLoader catalogs, MapControl control,
                             GalaxyViewService details, DomainSides sides) {
        this.sides = sides;
        this.frames = frames;
        this.systems = systems;
        this.planets = planets;
        this.lanes = lanes;
        this.colonies = colonies;
        this.fleets = fleets;
        this.ships = ships;
        this.encounters = encounters;
        this.bases = bases;
        this.defenses = defenses;
        this.catalogs = catalogs;
        this.control = control;
        this.details = details;
    }

    /** Lo que se sabe para pintar el sistema (se lee una vez por página). */
    private record Known(long gameId, long me, long now, Map<Long, String> names, Map<Long, String> alliances,
                         boolean visible) {

        String name(Long owner) {
            return owner == null ? "" : names.getOrDefault(owner, UNKNOWN_OWNER);
        }
    }

    /** La página de un sistema de la partida para quien tiene dominio en ella, o vacío. */
    @Transactional(readOnly = true)
    public Optional<SystemView.Page> page(long gameId, long systemId, long userId) {
        Optional<DomainFrameService.Owner> owner = frames.owner(gameId, userId);
        Optional<StarSystem> found = systems.findById(systemId)
                .filter(s -> s.getGalaxy().getGame().getId().equals(gameId));
        Optional<GalaxyViews.SystemDetail> detail = details.system(gameId, systemId, userId, false);
        if (owner.isEmpty() || found.isEmpty() || detail.isEmpty()) {
            return Optional.empty();
        }
        DomainFrameService.Owner o = owner.get();
        StarSystem s = found.get();
        Known k = new Known(gameId, o.player().getId(), o.game().currentGameSeconds(Instant.now()),
                control.owners(gameId, userId).names(), frames.alliances(o.game()), detail.get().visible());
        PlaceCatalog c = catalogs.load();
        List<Colony> here = colonies.findByGameIdOrderById(gameId).stream()
                .filter(col -> col.getPlanet().getSystem().getId().equals(s.getId())).toList();
        List<SystemView.Body> bodies = k.visible() ? bodies(s, detail.get(), here, c, k) : List.of();
        SystemView.Head head = head(s, detail.get(), here, k);
        DomainFrame.Place place = place(s, detail.get(), bodies.size(), k);
        DomainFrame frame = frames.frame(o, DomainNav.Page.SYSTEMS, place, sides.system(o, s));
        return Optional.of(new SystemView.Page(frame, head, k.visible(), combat(s, k), bodies, jumps(s, gameId),
                fleets(s, k), k.visible() ? facilities(s, k) : List.of()));
    }

    private static SystemView.Head head(StarSystem s, GalaxyViews.SystemDetail d, List<Colony> here, Known k) {
        boolean visible = d.visible();
        Long controller = visible ? s.getControllerId() : null;
        boolean mine = controller != null && controller == k.me();
        String control = controller == null ? "" : mine ? "tu dominio" : k.name(controller);
        List<Colony> own = here.stream().filter(c -> c.getOwner().getId() == k.me()).toList();
        boolean natal = own.stream().anyMatch(c -> c.getPlanet().isHome());
        String star = AstroVisuals.star(s.getStarTypeCode());
        return new SystemView.Head(s.getId(), s.getName(), d.starName(), star, s.getId(), s.getSolarEnergyPercent(),
                s.getSector().getName(), control, mine, natal, own.size());
    }

    /** El sistema como lugar de la cabecera: estrella, energía, planetas, sector y quién domina el sector. */
    private static DomainFrame.Place place(StarSystem s, GalaxyViews.SystemDetail d, int bodies, Known k) {
        Long ruler = s.getSector().getControllerId();
        String rulerName = ruler == null ? "nadie" : ruler == k.me() ? "tú" : k.name(ruler);
        return new DomainFrame.Place("sistema", "Sistema", s.getName(), List.of(
                d.starName() + " · energía solar " + s.getSolarEnergyPercent() + " %",
                (d.visible() ? DomainText.count(bodies, "planeta", "planetas") : "planetas desconocidos")
                        + " · Sector " + s.getSector().getName()),
                AstroVisuals.star(s.getStarTypeCode()), s.getId(), "Domina el sector:", rulerName,
                ruler == null ? "" : k.alliances().getOrDefault(ruler, ""));
    }

    // ---------- Planetas y lunas ----------

    private List<SystemView.Body> bodies(StarSystem s, GalaxyViews.SystemDetail d, List<Colony> here,
                                         PlaceCatalog c, Known k) {
        Map<Long, Planet> byId = new HashMap<>();
        planets.findBySystemIdOrderById(s.getId()).forEach(p -> byId.put(p.getId(), p));
        Map<Long, Colony> colonyByPlanet = new HashMap<>();
        here.forEach(col -> colonyByPlanet.put(col.getPlanet().getId(), col));
        List<String> sizes = c.sizes().stream().sorted(Comparator.comparingInt(PlanetSize::getDistricts))
                .map(PlanetSize::getCode).toList();
        return d.bodies().stream().filter(b -> byId.containsKey(b.id()))
                .sorted(Comparator.comparingInt(b -> byId.get(b.id()).getOrbit()))
                .map(b -> body(b, byId, colonyByPlanet, s, sizes, k, "")).toList();
    }

    private SystemView.Body body(GalaxyViews.BodyView b, Map<Long, Planet> byId, Map<Long, Colony> colonyByPlanet,
                                 StarSystem s, List<String> sizes, Known k, String parent) {
        Planet p = byId.get(b.id());
        String numeral = DomainViewService.numeral(b.name(), s.getName());
        Colony col = colonyByPlanet.get(b.id());
        String owner = "";
        String ownerName = "";
        long colonyId = 0;
        String population = "";
        if (col != null) {
            boolean mine = col.getOwner().getId() == k.me();
            owner = mine ? MINE : OTHER;
            ownerName = mine ? col.getName() : k.name(col.getOwner().getId());
            if (mine) {
                colonyId = col.getId();
                population = DomainText.count(Workforce.groupsOf(col.getPopulation()), "grupo", "grupos");
            }
        }
        List<SystemView.Body> moons = b.moons().stream().filter(m -> byId.containsKey(m.id()))
                .map(m -> body(m, byId, colonyByPlanet, s, sizes, k, numeral)).toList();
        String type = p.getTypeCode();
        return new SystemView.Body("p" + b.id(), numeral, b.name(), AstroVisuals.planetModel(type),
                AstroVisuals.planet(type), b.id(), AstroVisuals.scale(type, sizes.indexOf(p.getSizeCode()),
                sizes.size()), AstroVisuals.isBelt(type), b.typeName(), b.sizeName(), b.habitable(), owner,
                ownerName, colonyId, population, b.traits(), districts(b.districts()), sources(b.districts()), parent,
                moons);
    }

    /** Distritos por tipo, en el orden en que aparecen: "3 Habitable", "2 Minero". Pura. */
    static List<String> districts(List<GalaxyViews.DistrictView> list) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        list.forEach(d -> counts.merge(d.kind(), 1, Integer::sum));
        List<String> out = new ArrayList<>();
        counts.forEach((kind, n) -> out.add(n + " " + kind));
        return out;
    }

    /** Yacimientos sin repetir: "Hematita · Rica ★★". Pura. */
    static List<SystemView.Source> sources(List<GalaxyViews.DistrictView> list) {
        Set<SystemView.Source> out = new LinkedHashSet<>();
        list.forEach(d -> d.sources().forEach(src -> out.add(new SystemView.Source(src.code(), src.resource() + " · " + src.richness()
                + (src.stars() > 0 ? " " + "★".repeat(src.stars()) : "")))));
        return List.copyOf(out);
    }

    // ---------- Alrededor ----------

    /** Vecinos por ruta de salto, cada uno con la página de su sistema. */
    private List<SystemView.Jump> jumps(StarSystem s, long gameId) {
        List<StarSystem> out = new ArrayList<>();
        for (Hyperlane l : lanes.findByGalaxyIdOrderById(s.getGalaxy().getId())) {
            if (l.getSystemA().getId().equals(s.getId())) {
                out.add(l.getSystemB());
            } else if (l.getSystemB().getId().equals(s.getId())) {
                out.add(l.getSystemA());
            }
        }
        return out.stream().sorted(Comparator.comparing(StarSystem::getName))
                .map(n -> new SystemView.Jump(n.getName(),
                        n.getSector().getId().equals(s.getSector().getId()) ? "" : "Sector " + n.getSector().getName(),
                        href(gameId, n.getId())))
                .toList();
    }

    /** La página de un sistema. Pura. */
    static String href(long gameId, long systemId) {
        return "/games/" + gameId + "/systems/" + systemId;
    }

    /** Flotas paradas aquí, que salen o que llegan: las tuyas siempre, las ajenas solo con visión. */
    private List<SystemView.FleetRow> fleets(StarSystem s, Known k) {
        List<SystemView.FleetRow> out = new ArrayList<>();
        for (MapFleet f : fleets.findByGameIdOrderById(k.gameId())) {
            boolean at = f.getSystem().getId().equals(s.getId());
            boolean coming = f.moving() && f.getNextSystem().getId().equals(s.getId());
            boolean mine = f.getOwner().getId() == k.me();
            if (!(at || coming) || (!mine && !k.visible())) {
                continue;
            }
            String where;
            if (!f.moving()) {
                where = f.besieging() ? "Asediando una colonia" : "En el sistema";
            } else if (coming) {
                where = "Llega de " + f.getSystem().getName() + " en "
                        + ImperialCalendar.duration(Math.max(0, f.getLegEndAtGameSeconds() - k.now()));
            } else {
                where = "Sale hacia " + f.getNextSystem().getName();
            }
            int count = ships.findByFleetIdOrderByClassCode(f.getId()).stream().mapToInt(MapFleetShip::getCount).sum();
            out.add(new SystemView.FleetRow(mine ? f.getName() : "Flota ajena", mine,
                    mine ? "" : k.name(f.getOwner().getId()), where,
                    DomainText.count(count, "nave", "naves") + (mine ? " · " + f.getStance().getLabel() : "")));
        }
        return out;
    }

    /** La base del sistema y las defensas de las colonias. */
    private List<String> facilities(StarSystem s, Known k) {
        List<String> out = new ArrayList<>();
        Optional<SystemBase> base = bases.findBySystemId(s.getId());
        base.ifPresent(b -> out.add("Base de sistema, nivel " + b.getLevel() + " ("
                + (b.getOwner().getId() == k.me() ? "tuya" : k.name(b.getOwner().getId())) + ")"));
        Map<Long, Integer> units = new LinkedHashMap<>();
        Map<Long, String> names = new HashMap<>();
        for (ColonyDefenses.Defense d : defenses.bySystem(k.gameId()).getOrDefault(s.getId(), List.of())) {
            units.merge(d.colony().getId(), d.units(), Integer::sum);
            names.put(d.colony().getId(), d.colony().getName());
        }
        units.forEach((id, n) -> out.add("Defensas de " + names.get(id) + ": "
                + DomainText.count(n, "unidad en servicio", "unidades en servicio")));
        return out;
    }

    /** Aviso de un combate abierto en el sistema, si se ve (vacío si no). */
    private String combat(StarSystem s, Known k) {
        if (!k.visible()) {
            return "";
        }
        return encounters.findByGameIdOrderById(k.gameId()).stream()
                .filter(e -> e.open() && e.getSystem().getId().equals(s.getId())).findFirst()
                .map(SystemViewService::combatText).orElse("");
    }

    static String combatText(Encounter e) {
        return "Combate en curso en el sistema · " + SummaryViewService.rounds(e.getRounds()) + ".";
    }
}
