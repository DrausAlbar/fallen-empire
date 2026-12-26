package com.microgames.fallenempire.map.view;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.map.DistrictSource;
import com.microgames.fallenempire.map.DistrictSourceRepository;
import com.microgames.fallenempire.map.MapSight;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.PlanetDistrict;
import com.microgames.fallenempire.map.PlanetDistrictRepository;
import com.microgames.fallenempire.map.PlanetRepository;
import com.microgames.fallenempire.map.PlanetTraitRepository;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.map.catalog.DistrictRules;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.PlaceKind;
import com.microgames.fallenempire.map.catalog.RichnessLevel;
import com.microgames.fallenempire.map.catalog.StarType;

/**
 * Detalle de un sistema para el panel del mapa de la galaxia (docs/plan-colonias.md 1.7): su estrella y, si quien mira
 * tiene visión ({@link MapSight}), sus planetas, lunas, rasgos, distritos y fuentes. El personal lo ve todo. El mapa
 * entero lo da colony/view/GalaxyMapService.
 */
@Service
public class GalaxyViewService {

    private final StarSystemRepository systems;
    private final PlanetRepository planets;
    private final PlanetDistrictRepository districts;
    private final DistrictSourceRepository sources;
    private final PlanetTraitRepository traits;
    private final PlaceCatalogLoader catalogs;
    private final MapSight sight;

    public GalaxyViewService(StarSystemRepository systems, PlanetRepository planets, PlanetDistrictRepository districts,
                             DistrictSourceRepository sources, PlanetTraitRepository traits,
                             PlaceCatalogLoader catalogs, MapSight sight) {
        this.systems = systems;
        this.planets = planets;
        this.districts = districts;
        this.sources = sources;
        this.traits = traits;
        this.catalogs = catalogs;
        this.sight = sight;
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
            List<GalaxyViews.SourceView> sourceViews = sources.findByDistrictIdOrderBySlotAscIdAsc(d.getId()).stream()
                    .map(src -> source(c, src)).toList();
            districtViews.add(new GalaxyViews.DistrictView(d.getPosition(), c.name(PlaceKind.DISTRICT, d.getKindCode()),
                    DistrictRules.urbanizability(c, d.getKindCode(), d.zoneCodes())
                            .getLabel(), d.getSlots(),
                    d.zoneCodes().stream().map(z -> c.name(PlaceKind.ZONE, z)).toList(), sourceViews));
        }
        return new GalaxyViews.BodyView(p.getId(), p.getName(), c.name(PlaceKind.PLANET, p.getTypeCode()),
                c.name(PlaceKind.SIZE, p.getSizeCode()),
                p.getOrbitBand().isEmpty() ? "" : c.name(PlaceKind.ORBIT, p.getOrbitBand()), p.isHabitable(),
                DistrictRules.ORBITAL_SLOTS, p.isHome(), traitNames, districtViews, moons);
    }

    private static GalaxyViews.SourceView source(PlaceCatalog c, DistrictSource s) {
        String resource = c.resources().stream().filter(r -> r.getCode().equals(s.getResourceCode()))
                .map(Resource::getName).findFirst().orElse(s.getResourceCode());
        int stars = c.richness().stream().filter(r -> r.getCode().equals(s.getRichnessCode()))
                .mapToInt(RichnessLevel::getStars).findFirst().orElse(0);
        return new GalaxyViews.SourceView(s.getResourceCode(), resource,
                c.name(PlaceKind.RICHNESS, s.getRichnessCode()), stars, c.name(PlaceKind.DISTRICT, s.getKindCode()));
    }

    private static String color(PlaceCatalog c, StarSystem s) {
        return c.star(s.getStarTypeCode()).map(StarType::getColor).orElse("#FFFFFF");
    }
}