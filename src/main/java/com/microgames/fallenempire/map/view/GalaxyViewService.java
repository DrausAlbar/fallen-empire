package com.microgames.fallenempire.map.view;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.map.DistrictSource;
import com.microgames.fallenempire.map.DistrictSourceRepository;
import com.microgames.fallenempire.map.Galaxy;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.Hyperlane;
import com.microgames.fallenempire.map.HyperlaneRepository;
import com.microgames.fallenempire.map.MapControl;
import com.microgames.fallenempire.map.MapFleets;
import com.microgames.fallenempire.map.MapSight;
import com.microgames.fallenempire.map.NpcStations;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.PlanetDistrict;
import com.microgames.fallenempire.map.PlanetDistrictRepository;
import com.microgames.fallenempire.map.PlanetRepository;
import com.microgames.fallenempire.map.PlanetTraitRepository;
import com.microgames.fallenempire.map.Sector;
import com.microgames.fallenempire.map.SectorRepository;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.PlaceKind;
import com.microgames.fallenempire.map.catalog.RichnessLevel;
import com.microgames.fallenempire.map.catalog.StarType;

/**
 * Pantalla del mapa de una partida (docs/plan-colonias.md 1.7): todos conocen los sectores, las estrellas y las
 * rutas; los planetas, sus distritos y lo demás de un sistema solo se ven con visión ({@link MapSight}). El personal lo
 * ve todo.
 */
@Service
public class GalaxyViewService {

    /** Radio del círculo de un sector en el dibujo (algo mayor que el de sus sistemas). */
    static final int SECTOR_RADIUS = 1150;
    static final int LABEL_GAP = 90;
    /** Las flotas se dibujan por encima de su estrella. */
    static final int FLEET_OFFSET = 170;

    private final GalaxyRepository galaxies;
    private final SectorRepository sectors;
    private final StarSystemRepository systems;
    private final HyperlaneRepository lanes;
    private final PlanetRepository planets;
    private final PlanetDistrictRepository districts;
    private final DistrictSourceRepository sources;
    private final PlanetTraitRepository traits;
    private final PlaceCatalogLoader catalogs;
    private final MapSight sight;
    private final MapFleets fleets;
    private final MapControl control;

    public GalaxyViewService(GalaxyRepository galaxies, SectorRepository sectors, StarSystemRepository systems,
                             HyperlaneRepository lanes, PlanetRepository planets, PlanetDistrictRepository districts,
                             DistrictSourceRepository sources, PlanetTraitRepository traits,
                             PlaceCatalogLoader catalogs, MapSight sight, MapFleets fleets, MapControl control) {
        this.fleets = fleets;
        this.control = control;
        this.galaxies = galaxies;
        this.sectors = sectors;
        this.systems = systems;
        this.lanes = lanes;
        this.planets = planets;
        this.districts = districts;
        this.sources = sources;
        this.traits = traits;
        this.catalogs = catalogs;
        this.sight = sight;
    }

    /** La galaxia de una partida, o vacío si no tiene mapa. */
    @Transactional(readOnly = true)
    public Optional<GalaxyViews.GalaxyPage> page(long gameId, String gameName, long userId, boolean staff) {
        Optional<Galaxy> found = galaxies.findByGameId(gameId);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Galaxy g = found.get();
        PlaceCatalog c = catalogs.load();
        Set<Long> seen = staff ? Set.of() : sight.visibleSystems(gameId, userId);
        MapControl.Owners owners = control.owners(gameId, userId);
        List<GalaxyViews.SectorView> sectorViews = new ArrayList<>();
        for (Sector s : sectors.findByGalaxyIdOrderById(g.getId())) {
            sectorViews.add(new GalaxyViews.SectorView(s.getId(), s.getName(), s.getRole().name().toLowerCase(),
                    s.getRole().getLabel(), c.name(PlaceKind.SECTOR, s.getTypeCode()), s.getX(), s.getY(),
                    SECTOR_RADIUS, s.getY() - SECTOR_RADIUS - LABEL_GAP, owners.kind(s.getControllerId()),
                    owners.label(s.getControllerId())));
        }
        List<GalaxyViews.LaneView> laneViews = new ArrayList<>();
        for (Hyperlane l : lanes.findByGalaxyIdOrderById(g.getId())) {
            laneViews.add(new GalaxyViews.LaneView(l.getSystemA().getX(), l.getSystemA().getY(),
                    l.getSystemB().getX(), l.getSystemB().getY(), l.isInterSector()));
        }
        Set<Long> homes = new HashSet<>();
        for (Planet p : planets.findByGalaxyIdOrderById(g.getId())) {
            if (p.isHome()) {
                homes.add(p.getSystem().getId());
            }
        }
        List<GalaxyViews.SystemView> systemViews = new ArrayList<>();
        Map<Long, StarSystem> byId = new HashMap<>();
        List<StarSystem> allSystems = systems.findByGalaxyIdOrderById(g.getId());
        Set<Long> stations = new HashSet<>(NpcStations.stations(allSystems).values());
        for (StarSystem s : allSystems) {
            byId.put(s.getId(), s);
            boolean visible = staff || seen.contains(s.getId());
            systemViews.add(new GalaxyViews.SystemView(s.getId(), s.getName(),
                    c.name(PlaceKind.STAR, s.getStarTypeCode()), color(c, s), s.getSector().getId(), s.getX(),
                    s.getY(), visible, visible && homes.contains(s.getId()),
                    visible ? owners.kind(s.getControllerId()) : "",
                    visible ? owners.label(s.getControllerId()) : "", stations.contains(s.getId())));
        }
        return Optional.of(new GalaxyViews.GalaxyPage(gameId, gameName, g.getWidth(), g.getHeight(), staff,
                sectorViews, laneViews, systemViews, fleetViews(gameId, userId, staff, seen, byId)));
    }

    /**
     * Las flotas que ve el jugador: las suyas y las ajenas que están en un sistema que ve (o viajan desde o hacia
     * uno), dibujadas sobre su estrella o en su punto del tramo.
     */
    private List<GalaxyViews.FleetView> fleetViews(long gameId, long userId, boolean staff, Set<Long> seen,
                                                   Map<Long, StarSystem> byId) {
        List<GalaxyViews.FleetView> out = new ArrayList<>();
        for (MapFleets.Marker m : fleets.markers(gameId, userId)) {
            StarSystem from = byId.get(m.systemId());
            if (from == null) {
                continue;
            }
            StarSystem to = m.nextSystemId() == 0 ? null : byId.get(m.nextSystemId());
            boolean shown = staff || m.own() || seen.contains(m.systemId())
                    || (to != null && seen.contains(to.getId()));
            if (!shown) {
                continue;
            }
            double x = from.getX();
            double y = from.getY();
            if (to != null) {
                x += (to.getX() - from.getX()) * m.progress();
                y += (to.getY() - from.getY()) * m.progress();
            }
            out.add(new GalaxyViews.FleetView((int) Math.round(x), (int) Math.round(y) - FLEET_OFFSET, m.own(),
                    to != null, m.label()));
        }
        return out;
    }

    /** Detalle de un sistema de la partida, o vacío si no es suyo. */
    @Transactional(readOnly = true)
    public Optional<GalaxyViews.SystemDetail> system(long gameId, long systemId, long userId, boolean staff) {
        Optional<StarSystem> found = systems.findById(systemId)
                .filter(s -> s.getGalaxy().getGame().getId().equals(gameId));
        if (found.isEmpty()) {
            return Optional.empty();
        }
        StarSystem s = found.get();
        PlaceCatalog c = catalogs.load();
        boolean visible = staff || sight.visibleSystems(gameId, userId).contains(systemId);
        List<GalaxyViews.BodyView> bodies = visible ? bodies(c, s) : List.of();
        return Optional.of(new GalaxyViews.SystemDetail(s.getId(), s.getName(), s.getSector().getName(),
                c.name(PlaceKind.STAR, s.getStarTypeCode()), color(c, s), s.getSolarEnergyPercent(), visible, bodies));
    }

    // ---------- Piezas ----------

    private List<GalaxyViews.BodyView> bodies(PlaceCatalog c, StarSystem s) {
        List<Planet> all = planets.findBySystemIdOrderById(s.getId());
        Map<Long, List<Planet>> moons = new LinkedHashMap<>();
        for (Planet p : all) {
            if (p.isMoon()) {
                moons.computeIfAbsent(p.getParent().getId(), k -> new ArrayList<>()).add(p);
            }
        }
        List<GalaxyViews.BodyView> out = new ArrayList<>();
        for (Planet p : all) {
            if (!p.isMoon()) {
                List<GalaxyViews.BodyView> own = moons.getOrDefault(p.getId(), List.of()).stream()
                        .map(m -> body(c, m, List.of())).toList();
                out.add(body(c, p, own));
            }
        }
        return out;
    }

    private GalaxyViews.BodyView body(PlaceCatalog c, Planet p, List<GalaxyViews.BodyView> moons) {
        List<String> traitNames = traits.findByPlanetIdOrderById(p.getId()).stream()
                .map(t -> c.name(PlaceKind.TRAIT, t.getTraitCode())).toList();
        List<GalaxyViews.DistrictView> districtViews = new ArrayList<>();
        for (PlanetDistrict d : districts.findByPlanetIdOrderByPosition(p.getId())) {
            List<GalaxyViews.SourceView> sourceViews = sources.findByDistrictIdOrderById(d.getId()).stream()
                    .map(src -> source(c, src)).toList();
            districtViews.add(new GalaxyViews.DistrictView(d.getPosition(),
                    d.kindCodes().stream().map(k -> c.name(PlaceKind.DISTRICT, k)).toList(), sourceViews));
        }
        return new GalaxyViews.BodyView(p.getId(), p.getName(), c.name(PlaceKind.PLANET, p.getTypeCode()),
                c.name(PlaceKind.SIZE, p.getSizeCode()), p.getHabitabilityPercent(), p.isHome(), traitNames,
                districtViews, moons);
    }

    private static GalaxyViews.SourceView source(PlaceCatalog c, DistrictSource s) {
        String resource = c.resources().stream().filter(r -> r.getCode().equals(s.getResourceCode()))
                .map(Resource::getName).findFirst().orElse(s.getResourceCode());
        int stars = c.richness().stream().filter(r -> r.getCode().equals(s.getRichnessCode()))
                .mapToInt(RichnessLevel::getStars).findFirst().orElse(0);
        return new GalaxyViews.SourceView(resource, c.name(PlaceKind.RICHNESS, s.getRichnessCode()), stars,
                c.name(PlaceKind.DISTRICT, s.getKindCode()));
    }

    private static String color(PlaceCatalog c, StarSystem s) {
        return c.star(s.getStarTypeCode()).map(StarType::getColor).orElse("#FFFFFF");
    }
}