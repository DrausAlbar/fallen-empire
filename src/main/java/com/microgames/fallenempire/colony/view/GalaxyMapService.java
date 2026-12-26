package com.microgames.fallenempire.colony.view;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.factions.Markets;
import com.microgames.fallenempire.factions.catalog.Faction;
import com.microgames.fallenempire.factions.catalog.FactionRepository;
import com.microgames.fallenempire.fleet.rules.Routes;
import com.microgames.fallenempire.logistics.LogisticsOrder;
import com.microgames.fallenempire.logistics.LogisticsOrderRepository;
import com.microgames.fallenempire.map.Galaxy;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.Hyperlane;
import com.microgames.fallenempire.map.HyperlaneRepository;
import com.microgames.fallenempire.map.MapControl;
import com.microgames.fallenempire.map.MapFleets;
import com.microgames.fallenempire.map.MapSight;
import com.microgames.fallenempire.map.NpcStations;
import com.microgames.fallenempire.map.Sector;
import com.microgames.fallenempire.map.SectorRepository;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.PlaceKind;
import com.microgames.fallenempire.warfare.Encounter;
import com.microgames.fallenempire.warfare.EncounterRepository;

/**
 * Mapa de la galaxia de la web de colonias ({@link GalaxyMap}): todos conocen los sectores, las estrellas, las rutas,
 * quién domina cada sector y las estaciones de mercado; lo de dentro de un sistema (quién lo controla, sus colonias,
 * combates y flotas ajenas) solo se ve con visión ({@link MapSight}). El personal lo ve todo. Cada pieza en su función;
 * {@link #data} las junta.
 */
@Service
public class GalaxyMapService {

    /** Unidades del mapa dibujado por unidad de la galaxia (los sistemas de un sector quedan a unas 115 del centro). */
    static final double MAP_SCALE = 0.12;
    /** Radio de un sector en unidades de la galaxia: algo mayor que el círculo donde se colocan sus sistemas (950). */
    static final double SECTOR_RADIUS = 1150;
    /** Margen de la galaxia dibujada alrededor de los sectores (el disco y la retícula llegan hasta ahí). */
    static final double RADIUS_MARGIN = 1.25;

    /** Clave de quien mira en los dueños (los scripts la reconocen) y tonos de color (css/mapa-galaxia.css). */
    static final String MINE = "tuyo";
    static final String ALLY = "aliado";
    static final String RIVAL = "rival";
    static final String FACTION = "faccion";
    /** Tono de cada facción del catálogo; una facción nueva sale con el tono común {@link #FACTION}. */
    static final Map<String, String> FACTION_TONES = Map.of("FAC01", "imperio", "FAC02", "legitimistas",
            "FAC03", "constitucionalistas", "FAC04", "autonomistas");

    static final String COMBAT = "Combate en curso";
    static final String NOTE_ALL = "Personal: ves todos los sistemas.";
    static final String NOTE_SIGHT = "Conoces las estrellas, los sectores y las rutas. Lo de dentro de un sistema "
            + "(planetas, colonias, flotas) solo se ve si tienes allí una colonia, una base o una flota.";

    private final GalaxyRepository galaxies;
    private final SectorRepository sectors;
    private final StarSystemRepository systems;
    private final HyperlaneRepository lanes;
    private final ColonyRepository colonies;
    private final FactionRepository factions;
    private final EncounterRepository encounters;
    private final LogisticsOrderRepository logistics;
    private final ResourceRepository resources;
    private final PlaceCatalogLoader catalogs;
    private final MapSight sight;
    private final MapControl control;
    private final MapFleets fleets;
    private final DomainFrameService frames;
    private final StartViewService starts;

    public GalaxyMapService(GalaxyRepository galaxies, SectorRepository sectors, StarSystemRepository systems,
                            HyperlaneRepository lanes, ColonyRepository colonies, FactionRepository factions,
                            EncounterRepository encounters, LogisticsOrderRepository logistics,
                            ResourceRepository resources, PlaceCatalogLoader catalogs, MapSight sight,
                            MapControl control, MapFleets fleets, DomainFrameService frames,
                            StartViewService starts) {
        this.galaxies = galaxies;
        this.sectors = sectors;
        this.systems = systems;
        this.lanes = lanes;
        this.colonies = colonies;
        this.factions = factions;
        this.encounters = encounters;
        this.logistics = logistics;
        this.resources = resources;
        this.catalogs = catalogs;
        this.sight = sight;
        this.control = control;
        this.fleets = fleets;
        this.frames = frames;
        this.starts = starts;
    }

    /** La página del mapa de una partida, o vacío si no tiene mapa. */
    @Transactional(readOnly = true)
    public Optional<GalaxyMap.Page> page(long gameId, String gameName, String date, long userId, boolean staff) {
        if (galaxies.findByGameId(gameId).isEmpty()) {
            return Optional.empty();
        }
        DomainNav.Nav nav = DomainNav.of(gameId, DomainNav.Page.MAP, domainName(gameId, userId), List.of());
        return Optional.of(new GalaxyMap.Page(gameId, gameName, date == null ? "" : date,
                DomainFrameService.DEFAULT_ORN_SET, nav, starts.startChoice(gameId, userId).orElse(null), staff));
    }

    /** Lo que se dibuja del mapa de una partida para quien mira, o vacío si no tiene mapa. */
    @Transactional(readOnly = true)
    public Optional<GalaxyMap.Data> data(long gameId, long userId, boolean staff) {
        Optional<Galaxy> found = galaxies.findByGameId(gameId);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Galaxy g = found.get();
        PlaceCatalog c = catalogs.load();
        List<Sector> sectorList = sectors.findByGalaxyIdOrderById(g.getId());
        List<StarSystem> systemList = systems.findByGalaxyIdOrderById(g.getId());
        List<Hyperlane> laneList = lanes.findByGalaxyIdOrderById(g.getId());
        List<Faction> factionList = factions.findAllByOrderByCode();
        MapControl.Owners names = control.owners(gameId, userId);
        long viewer = names.viewerId();
        Set<Long> seen = staff ? ids(systemList) : sight.visibleSystems(gameId, userId);
        Projection p = Projection.of(sectorList);

        Map<String, GalaxyMap.Owner> owners = owners(viewer, names.names(), frames.alliances(g.getGame()),
                factionList, domainName(gameId, userId));
        List<GalaxyMap.Sector> sectorViews = sectorList.stream()
                .map(s -> sector(c, p, s, sectorControl(s, viewer, factionList))).toList();
        Map<Long, List<Colony>> bySystem = new HashMap<>();
        colonies.findByGameIdOrderById(gameId).forEach(col ->
                bySystem.computeIfAbsent(col.getPlanet().getSystem().getId(), k -> new ArrayList<>()).add(col));
        Map<Long, String> stationNames = stations(systemList, factionList);
        Set<Long> combats = combats(encounters.findByGameIdOrderById(gameId));
        List<GalaxyMap.SystemPoint> systemViews = new ArrayList<>();
        for (StarSystem s : systemList) {
            boolean visible = seen.contains(s.getId());
            List<Colony> here = bySystem.getOrDefault(s.getId(), List.of());
            systemViews.add(new GalaxyMap.SystemPoint(s.getId(), s.getName(), p.x(s.getX()), p.y(s.getY()),
                    s.getSector().getId(), AstroVisuals.star(s.getStarTypeCode()), seed(s.getId()),
                    systemControl(s, visible, viewer, factionList), s.getSolarEnergyPercent(), visible,
                    visible ? colonyCounts(here, viewer) : List.of(), natal(here, viewer),
                    stationNames.get(s.getId()), visible && combats.contains(s.getId()) ? COMBAT : null,
                    ownColonies(here, viewer)));
        }
        List<GalaxyMap.Lane> laneViews = laneList.stream()
                .map(l -> new GalaxyMap.Lane(l.getSystemA().getId(), l.getSystemB().getId(), l.isInterSector()))
                .toList();
        return Optional.of(new GalaxyMap.Data(p.radius(sectorList), sectorViews, systemViews, laneViews, owners,
                flows(viewer, systemList, laneList), fleets(gameId, userId, staff, seen, systemList, p),
                staff ? NOTE_ALL : NOTE_SIGHT));
    }

    // ---------- Piezas ----------

    /**
     * Paso de las coordenadas de la galaxia a las del mapa dibujado: el centro de los sectores pasa a 0,0 y todo se
     * escala por {@link #MAP_SCALE}. Pura.
     */
    record Projection(double cx, double cy) {

        static Projection of(List<Sector> sectors) {
            if (sectors.isEmpty()) {
                return new Projection(0, 0);
            }
            int minX = sectors.stream().mapToInt(Sector::getX).min().orElse(0);
            int maxX = sectors.stream().mapToInt(Sector::getX).max().orElse(0);
            int minY = sectors.stream().mapToInt(Sector::getY).min().orElse(0);
            int maxY = sectors.stream().mapToInt(Sector::getY).max().orElse(0);
            return new Projection((minX + maxX) / 2.0, (minY + maxY) / 2.0);
        }

        double x(double galaxyX) {
            return round((galaxyX - cx) * MAP_SCALE);
        }

        double y(double galaxyY) {
            return round((galaxyY - cy) * MAP_SCALE);
        }

        /** Radio de la galaxia dibujada: hasta el borde del sector más lejano del centro, con margen. */
        double radius(List<Sector> sectors) {
            double far = sectors.stream().mapToDouble(s -> Math.hypot(s.getX() - cx, s.getY() - cy)).max().orElse(0);
            return Math.ceil((far + SECTOR_RADIUS) * MAP_SCALE * RADIUS_MARGIN);
        }

        private static double round(double v) {
            return Math.round(v * 10) / 10.0;
        }
    }

    private static GalaxyMap.Sector sector(PlaceCatalog c, Projection p, Sector s, String control) {
        return new GalaxyMap.Sector(s.getId(), "Sector " + s.getName(), AstroVisuals.sector(s.getTypeCode()),
                c.name(PlaceKind.SECTOR, s.getTypeCode()), seed(s.getId()), p.x(s.getX()), p.y(s.getY()),
                Math.round(SECTOR_RADIUS * MAP_SCALE), control);
    }

    /** Semilla estable del dibujo de un sector o una estrella (variante de imagen y fase del brillo). */
    static int seed(long id) {
        return (int) Math.floorMod(id * 2_654_435_761L, 100_000L);
    }

    /** Clave de un jugador en los dueños: {@link #MINE} si es quien mira. */
    static String playerKey(long playerId, long viewerId) {
        return playerId == viewerId ? MINE : "j" + playerId;
    }

    /**
     * Los dueños posibles: quien mira (si juega), los demás jugadores (aliados si comparten alianza con él) y las
     * facciones. Pura.
     */
    static Map<String, GalaxyMap.Owner> owners(long viewerId, Map<Long, String> names, Map<Long, String> alliances,
                                               List<Faction> factionList, String domainName) {
        Map<String, GalaxyMap.Owner> out = new LinkedHashMap<>();
        String mine = alliances.getOrDefault(viewerId, "");
        if (viewerId != 0) {
            out.put(MINE, new GalaxyMap.Owner("Tu " + domainName.toLowerCase(), mine, MINE));
        }
        new TreeMap<>(names).forEach((id, name) -> {
            if (id != viewerId) {
                String alliance = alliances.getOrDefault(id, "");
                boolean ally = !mine.isEmpty() && mine.equals(alliance);
                out.put(playerKey(id, viewerId), new GalaxyMap.Owner(name, alliance, ally ? ALLY : RIVAL));
            }
        });
        for (Faction f : factionList) {
            out.put(f.getCode(), new GalaxyMap.Owner(f.getName(), "", FACTION_TONES.getOrDefault(f.getCode(), FACTION)));
        }
        return out;
    }

    /** Quién domina un sector: el jugador que lo domina o, en los sectores no jugadores sin dueño, su facción. */
    static String sectorControl(Sector s, long viewerId, List<Faction> factionList) {
        if (s.getControllerId() != null) {
            return playerKey(s.getControllerId(), viewerId);
        }
        return Markets.factionOf(s, factionList).map(Faction::getCode).orElse(null);
    }

    /**
     * Quién controla un sistema: el jugador, solo con visión; si no hay jugador y su sector es de una facción sin
     * dueño, la facción (eso lo sabe todo el mundo).
     */
    static String systemControl(StarSystem s, boolean visible, long viewerId, List<Faction> factionList) {
        if (visible && s.getControllerId() != null) {
            return playerKey(s.getControllerId(), viewerId);
        }
        if (s.getControllerId() == null && s.getSector().getControllerId() == null) {
            return Markets.factionOf(s.getSector(), factionList).map(Faction::getCode).orElse(null);
        }
        return null;
    }

    /** Colonias de un sistema por dueño: las de quien mira primero y las demás por orden de fundación. */
    static List<GalaxyMap.ColonyCount> colonyCounts(List<Colony> here, long viewerId) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        here.stream().filter(c -> c.getOwner().getId() == viewerId).forEach(c -> counts.merge(MINE, 1, Integer::sum));
        here.stream().filter(c -> c.getOwner().getId() != viewerId)
                .forEach(c -> counts.merge(playerKey(c.getOwner().getId(), viewerId), 1, Integer::sum));
        List<GalaxyMap.ColonyCount> out = new ArrayList<>();
        counts.forEach((k, n) -> out.add(new GalaxyMap.ColonyCount(k, n)));
        return out;
    }

    private static boolean natal(List<Colony> here, long viewerId) {
        return here.stream().anyMatch(c -> c.getOwner().getId() == viewerId && c.getPlanet().isHome());
    }

    private static List<GalaxyMap.OwnColony> ownColonies(List<Colony> here, long viewerId) {
        return here.stream().filter(c -> c.getOwner().getId() == viewerId)
                .map(c -> new GalaxyMap.OwnColony(c.getId(), c.getName())).toList();
    }

    /** Texto de la estación de mercado de cada sistema que tiene una (todos saben dónde están). */
    static Map<Long, String> stations(List<StarSystem> systemList, List<Faction> factionList) {
        Map<Long, Sector> sectorOf = new HashMap<>();
        systemList.forEach(s -> sectorOf.put(s.getSector().getId(), s.getSector()));
        Map<Long, String> out = new HashMap<>();
        NpcStations.stations(systemList).forEach((sectorId, systemId) -> out.put(systemId,
                Markets.factionOf(sectorOf.get(sectorId), factionList).map(f -> "Estación de " + f.getName())
                        .orElse("Estación de mercado")));
        return out;
    }

    /** Sistemas con un combate abierto. */
    static Set<Long> combats(List<Encounter> list) {
        Set<Long> out = new HashSet<>();
        list.stream().filter(Encounter::open).forEach(e -> out.add(e.getSystem().getId()));
        return out;
    }

    /**
     * Los envíos de logística activos de quien mira, con el camino más corto entre origen y destino; los repetidos
     * (misma mercancía y camino) salen una vez.
     */
    private List<GalaxyMap.Flow> flows(long viewerId, List<StarSystem> systemList, List<Hyperlane> laneList) {
        if (viewerId == 0) {
            return List.of();
        }
        List<LogisticsOrder> orders = logistics.findByOwnerIdOrderById(viewerId).stream()
                .filter(o -> !o.isPaused()).toList();
        if (orders.isEmpty()) {
            return List.of();
        }
        Map<String, String> resourceNames = new HashMap<>();
        resources.findAll().forEach(r -> resourceNames.put(r.getCode(), r.getName()));
        Map<Long, List<Routes.Edge>> graph = graph(laneList);
        Set<GalaxyMap.Flow> out = new LinkedHashSet<>();
        for (LogisticsOrder o : orders) {
            long from = o.getOrigin().getPlanet().getSystem().getId();
            long to = o.getDestination().getPlanet().getSystem().getId();
            List<Long> path = Routes.shortestPath(graph, from, to);
            if (!path.isEmpty()) {
                List<Long> camino = new ArrayList<>();
                camino.add(from);
                camino.addAll(path);
                out.add(new GalaxyMap.Flow(o.getResourceCode(),
                        resourceNames.getOrDefault(o.getResourceCode(), o.getResourceCode()), List.copyOf(camino)));
            }
        }
        return List.copyOf(out);
    }

    /** Las rutas como grafo, con su longitud (la distancia entre sus estrellas). */
    static Map<Long, List<Routes.Edge>> graph(List<Hyperlane> laneList) {
        List<Routes.Lane> list = new ArrayList<>();
        for (Hyperlane l : laneList) {
            StarSystem a = l.getSystemA();
            StarSystem b = l.getSystemB();
            list.add(new Routes.Lane(a.getId(), b.getId(), Math.hypot(a.getX() - b.getX(), a.getY() - b.getY())));
        }
        return Routes.graph(list);
    }

    /**
     * Las flotas que ve quien mira: las suyas y las ajenas que están en un sistema que ve (o viajan desde o hacia
     * uno), en su estrella o en su punto del tramo.
     */
    private List<GalaxyMap.Fleet> fleets(long gameId, long userId, boolean staff, Set<Long> seen,
                                         List<StarSystem> systemList, Projection p) {
        Map<Long, StarSystem> byId = new HashMap<>();
        systemList.forEach(s -> byId.put(s.getId(), s));
        List<GalaxyMap.Fleet> out = new ArrayList<>();
        for (MapFleets.Marker m : fleets.markers(gameId, userId)) {
            StarSystem from = byId.get(m.systemId());
            StarSystem to = m.nextSystemId() == 0 ? null : byId.get(m.nextSystemId());
            if (from == null || !(staff || m.own() || seen.contains(from.getId())
                    || (to != null && seen.contains(to.getId())))) {
                continue;
            }
            double x = from.getX();
            double y = from.getY();
            if (to != null) {
                x += (to.getX() - from.getX()) * m.progress();
                y += (to.getY() - from.getY()) * m.progress();
            }
            out.add(new GalaxyMap.Fleet(p.x(x), p.y(y), m.own(), to != null, m.label(), from.getId(),
                    to == null ? null : to.getId()));
        }
        return out;
    }

    private String domainName(long gameId, long userId) {
        return frames.owner(gameId, userId).map(o -> DomainFrameService.domainName(o.empire()))
                .orElse(DomainFrameService.DEFAULT_DOMAIN_NAME);
    }

    private static Set<Long> ids(List<StarSystem> list) {
        Set<Long> out = new HashSet<>();
        list.forEach(s -> out.add(s.getId()));
        return out;
    }
}
