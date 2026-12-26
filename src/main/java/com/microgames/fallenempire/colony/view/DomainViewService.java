package com.microgames.fallenempire.colony.view;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.map.Galaxy;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.Hyperlane;
import com.microgames.fallenempire.map.HyperlaneRepository;
import com.microgames.fallenempire.map.MapControl;
import com.microgames.fallenempire.map.MapSight;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.PlanetRepository;
import com.microgames.fallenempire.map.Sector;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.PlaceKind;
import com.microgames.fallenempire.map.catalog.PlanetSize;
import com.microgames.fallenempire.map.catalog.StarType;
import com.microgames.fallenempire.victory.ControlStep;

/**
 * Página Dominio (docs/web-colonias.md): los sectores donde el jugador tiene colonias, en el orden en que llegó a
 * ellos, con quién los domina y su poder político en cada uno; dentro, sus sistemas (estrella, energía, quién los
 * controla, rutas de salto) y los planetas de los que se ven, con la marca de su dueño. Lo que no ve el jugador (los
 * planetas y el control de un sistema sin visión) no se enseña, como en el mapa.
 */
@Service
public class DomainViewService {

    /** Marcas de dueño de los planetas y del control de los sistemas (clases CSS y data-control). */
    static final String MINE = "tuyo";
    static final String OTHER = "otro";

    private final DomainFrameService frames;
    private final ColonyRepository colonies;
    private final GalaxyRepository galaxies;
    private final StarSystemRepository systems;
    private final PlanetRepository planets;
    private final HyperlaneRepository lanes;
    private final PlaceCatalogLoader catalogs;
    private final MapSight sight;
    private final MapControl control;
    private final ControlStep power;
    private final DomainSides sides;

    public DomainViewService(DomainFrameService frames, ColonyRepository colonies, GalaxyRepository galaxies,
                             StarSystemRepository systems, PlanetRepository planets, HyperlaneRepository lanes,
                             PlaceCatalogLoader catalogs, MapSight sight, MapControl control, ControlStep power,
                             DomainSides sides) {
        this.sides = sides;
        this.frames = frames;
        this.colonies = colonies;
        this.galaxies = galaxies;
        this.systems = systems;
        this.planets = planets;
        this.lanes = lanes;
        this.catalogs = catalogs;
        this.sight = sight;
        this.control = control;
        this.power = power;
    }

    /** Lo que se sabe de la partida para pintar los sectores (se lee una vez por página). */
    private record Known(PlaceCatalog catalog, long viewer, Map<Long, String> names, Map<Long, String> alliances,
                         Set<Long> visible, Map<Long, Colony> colonyByPlanet, Map<Long, List<Planet>> planetsBySystem,
                         Map<Long, List<StarSystem>> neighbours, Map<Long, Map<Long, Double>> power,
                         List<String> sizeOrder) {
    }

    /** Lo del jugador en una partida: su dueño, la galaxia, lo que sabe y sus colonias. */
    private record Scope(DomainFrameService.Owner owner, Galaxy galaxy, Known known, List<Colony> mine) {
    }

    private Optional<Scope> scope(long gameId, long userId) {
        Optional<DomainFrameService.Owner> owner = frames.owner(gameId, userId);
        Optional<Galaxy> galaxy = galaxies.findByGameId(gameId);
        if (owner.isEmpty() || galaxy.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Scope(owner.get(), galaxy.get(), known(owner.get(), galaxy.get(), userId),
                colonies.findByOwnerIdOrderById(owner.get().player().getId())));
    }

    /** Los sectores con colonias del jugador, con todos sus sistemas; vacío si no tiene dominio en la partida. */
    @Transactional(readOnly = true)
    public Optional<DomainView.Page> page(long gameId, long userId) {
        return scope(gameId, userId).map(this::sectorsPage);
    }

    private DomainView.Page sectorsPage(Scope x) {
        Known k = x.known();
        Map<Long, Sector> sectors = new LinkedHashMap<>();
        for (Colony c : x.mine()) {
            Sector s = c.getPlanet().getSystem().getSector();
            sectors.putIfAbsent(s.getId(), s);
        }
        Map<Long, List<StarSystem>> bySector = new HashMap<>();
        for (StarSystem s : systems.findByGalaxyIdOrderById(x.galaxy().getId())) {
            bySector.computeIfAbsent(s.getSector().getId(), id -> new ArrayList<>()).add(s);
        }
        List<DomainView.SectorCard> cards = new ArrayList<>();
        int systemCount = 0;
        int ruled = 0;
        for (Sector s : sectors.values()) {
            List<StarSystem> its = bySector.getOrDefault(s.getId(), List.of());
            systemCount += its.size();
            ruled += Long.valueOf(k.viewer()).equals(s.getControllerId()) ? 1 : 0;
            cards.add(sector(s, its, x.mine(), k));
        }
        return new DomainView.Page(frame(x, DomainNav.Page.SECTORS),
                figures(sectors.size(), systemCount, x.mine().size(), ruled), cards, maxSolar(k));
    }

    /** Los sistemas donde el jugador tiene colonias, en el orden en que las fundó; vacío si no tiene dominio. */
    @Transactional(readOnly = true)
    public Optional<DomainView.SystemsPage> systems(long gameId, long userId) {
        return scope(gameId, userId).map(this::systemsPage);
    }

    private DomainView.SystemsPage systemsPage(Scope x) {
        Known k = x.known();
        Map<Long, StarSystem> own = new LinkedHashMap<>();
        x.mine().forEach(c -> own.putIfAbsent(c.getPlanet().getSystem().getId(), c.getPlanet().getSystem()));
        List<DomainView.SystemLine> lines = own.values().stream()
                .map(s -> new DomainView.SystemLine("Sector " + s.getSector().getName(), system(s, k))).toList();
        int controlled = (int) own.values().stream()
                .filter(s -> Long.valueOf(k.viewer()).equals(s.getControllerId())).count();
        return new DomainView.SystemsPage(frame(x, DomainNav.Page.SYSTEMS),
                systemFigures(lines.size(), x.mine().size(), controlled), lines, maxSolar(k));
    }

    /** Sistemas con colonias, colonias y cuántos de esos sistemas controla. Pura. */
    static List<ColoniesView.Figure> systemFigures(int systems, int colonyCount, int controlled) {
        return List.of(
                new ColoniesView.Figure(DomainText.number(systems), systems == 1 ? "sistema" : "sistemas"),
                new ColoniesView.Figure(DomainText.number(colonyCount), colonyCount == 1 ? "colonia" : "colonias"),
                new ColoniesView.Figure(DomainText.number(controlled),
                        controlled == 1 ? "sistema controlado" : "sistemas controlados"));
    }

    private DomainFrame frame(Scope x, DomainNav.Page page) {
        return frames.general(x.owner(), page, sides.domain(x.owner(), page));
    }

    /** La estrella más fuerte del catálogo: la escala de la barra de energía. */
    private static int maxSolar(Known k) {
        return k.catalog().stars().stream().mapToInt(StarType::getSolarEnergyPercent).max().orElse(100);
    }

    private Known known(DomainFrameService.Owner o, Galaxy galaxy, long userId) {
        long gameId = o.game().getId();
        MapControl.Owners owners = control.owners(gameId, userId);
        Map<Long, Colony> byPlanet = new HashMap<>();
        for (Colony c : colonies.findByGameIdOrderById(gameId)) {
            byPlanet.put(c.getPlanet().getId(), c);
        }
        Map<Long, List<Planet>> bySystem = new HashMap<>();
        for (Planet p : planets.findByGalaxyIdOrderById(galaxy.getId())) {
            if (!p.isMoon()) {
                bySystem.computeIfAbsent(p.getSystem().getId(), x -> new ArrayList<>()).add(p);
            }
        }
        bySystem.values().forEach(l -> l.sort(Comparator.comparingInt(Planet::getOrbit)));
        Map<Long, List<StarSystem>> neighbours = new HashMap<>();
        for (Hyperlane l : lanes.findByGalaxyIdOrderById(galaxy.getId())) {
            neighbours.computeIfAbsent(l.getSystemA().getId(), x -> new ArrayList<>()).add(l.getSystemB());
            neighbours.computeIfAbsent(l.getSystemB().getId(), x -> new ArrayList<>()).add(l.getSystemA());
        }
        PlaceCatalog catalog = catalogs.load();
        List<String> sizes = catalog.sizes().stream().sorted(Comparator.comparingInt(PlanetSize::getDistricts))
                .map(PlanetSize::getCode).toList();
        return new Known(catalog, o.player().getId(), owners.names(), frames.alliances(o.game()),
                sight.visibleSystems(gameId, userId), byPlanet, bySystem, neighbours, power.power(gameId), sizes);
    }

    /** Sectores, sistemas y colonias, y cuántos sectores domina. Pura. */
    static List<ColoniesView.Figure> figures(int sectors, int systems, int colonyCount, int ruled) {
        return List.of(
                new ColoniesView.Figure(DomainText.number(sectors), sectors == 1 ? "sector" : "sectores"),
                new ColoniesView.Figure(DomainText.number(systems), systems == 1 ? "sistema" : "sistemas"),
                new ColoniesView.Figure(DomainText.number(colonyCount), colonyCount == 1 ? "colonia" : "colonias"),
                new ColoniesView.Figure(DomainText.number(ruled),
                        ruled == 1 ? "sector dominado" : "sectores dominados"));
    }

    private DomainView.SectorCard sector(Sector s, List<StarSystem> its, List<Colony> mine, Known k) {
        long own = mine.stream().filter(c -> c.getPlanet().getSystem().getSector().getId().equals(s.getId())).count();
        String summary = k.catalog().name(PlaceKind.SECTOR, s.getTypeCode()) + " · "
                + DomainText.count(its.size(), "sistema", "sistemas") + " · "
                + DomainText.count(own, "colonia tuya", "colonias tuyas");
        Map<Long, Double> sectorPower = new TreeMap<>();
        for (StarSystem sys : its) {
            k.power().getOrDefault(sys.getId(), Map.of()).forEach((p, v) -> sectorPower.merge(p, v, Double::sum));
        }
        double total = sectorPower.values().stream().mapToDouble(Double::doubleValue).sum();
        double myPower = sectorPower.getOrDefault(k.viewer(), 0.0);
        Long ruler = s.getControllerId();
        String rulerKind = ruler == null ? "" : ruler == k.viewer() ? "mine" : "other";
        String rulerName = ruler == null ? "" : k.names().getOrDefault(ruler, "otro jugador");
        List<DomainView.SystemRow> rows = its.stream().map(sys -> system(sys, k)).toList();
        return new DomainView.SectorCard(s.getId(), s.getName(), AstroVisuals.sector(s.getTypeCode()), s.getId(),
                summary, rulerKind, rulerName, ruler == null ? "" : k.alliances().getOrDefault(ruler, ""),
                DomainText.number(Math.round(myPower)), DomainText.number(Math.round(total)),
                percent(myPower, total), rows);
    }

    /** Parte del total, de 0 a 100. Pura. */
    static int percent(double part, double total) {
        return total <= 0 ? 0 : (int) Math.round(Math.max(0, Math.min(1, part / total)) * 100);
    }

    private DomainView.SystemRow system(StarSystem s, Known k) {
        boolean visible = k.visible().contains(s.getId());
        String controlled = "";
        if (visible && s.getControllerId() != null) {
            controlled = s.getControllerId() == k.viewer() ? MINE
                    : k.names().getOrDefault(s.getControllerId(), "otro jugador");
        }
        List<DomainView.PlanetDot> dots = visible
                ? k.planetsBySystem().getOrDefault(s.getId(), List.of()).stream().map(p -> planet(p, s, k)).toList()
                : List.of();
        String star = AstroVisuals.star(s.getStarTypeCode());
        return new DomainView.SystemRow(s.getId(), s.getName(), star, star, s.getId(),
                k.catalog().name(PlaceKind.STAR, s.getStarTypeCode()), s.getSolarEnergyPercent(), controlled,
                jumps(s, k.neighbours().getOrDefault(s.getId(), List.of())), visible, dots);
    }

    private DomainView.PlanetDot planet(Planet p, StarSystem s, Known k) {
        Colony c = k.colonyByPlanet().get(p.getId());
        String owner = "";
        String ownerName = "";
        if (c != null) {
            boolean mine = c.getOwner().getId() == k.viewer();
            owner = mine ? MINE : OTHER;
            ownerName = mine ? c.getName() : k.names().getOrDefault(c.getOwner().getId(), "otro jugador");
        }
        return new DomainView.PlanetDot(numeral(p.getName(), s.getName()), AstroVisuals.planet(p.getTypeCode()),
                AstroVisuals.planetModel(p.getTypeCode()), p.getId(),
                AstroVisuals.scale(p.getTypeCode(), k.sizeOrder().indexOf(p.getSizeCode()), k.sizeOrder().size()),
                AstroVisuals.isBelt(p.getTypeCode()), k.catalog().name(PlaceKind.PLANET, p.getTypeCode()), owner,
                ownerName);
    }

    /** El nombre del planeta sin el del sistema: "Vela III" en Vela → "III". Pura. */
    static String numeral(String planet, String system) {
        String prefix = system + " ";
        return planet.startsWith(prefix) && planet.length() > prefix.length() ? planet.substring(prefix.length())
                : planet;
    }

    /** Vecinos por ruta de salto, con su sector si es otro: "Kesra, Ilyra (Sector Ardent)". Pura. */
    static String jumps(StarSystem s, List<StarSystem> neighbours) {
        return String.join(", ", neighbours.stream().sorted(Comparator.comparing(StarSystem::getName))
                .map(n -> n.getSector().getId().equals(s.getSector().getId()) ? n.getName()
                        : n.getName() + " (Sector " + n.getSector().getName() + ")")
                .toList());
    }
}
