package com.microgames.fallenempire.map.generation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.microgames.fallenempire.map.catalog.GalaxyTemplate;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceKind;
import com.microgames.fallenempire.map.catalog.PlaceOdds;
import com.microgames.fallenempire.map.catalog.SectorRole;
import com.microgames.fallenempire.map.catalog.SectorType;
import com.microgames.fallenempire.map.catalog.StarType;
import com.microgames.fallenempire.map.catalog.WeightTable;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Body;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.District;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Lane;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.SectorSpot;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.SystemSpot;
import com.microgames.fallenempire.map.generation.Geometry.Point;
import com.microgames.fallenempire.map.generation.Work.Sector;
import com.microgames.fallenempire.map.generation.Work.Sys;

/**
 * Generador del mapa de una partida, puro y determinista (docs/plan-colonias.md 6.1): con el mismo catálogo, plantilla,
 * jugadores, nombres y semilla sale el mismo mapa. Junta las piezas en cascada, con un único azar:
 * <ol>
 * <li>qué sectores hay ({@link SectorPlan}) y dónde van ({@link SectorLayout});</li>
 * <li>la riqueza de cada sector (la de su tipo con su variación);</li>
 * <li>el sector inicial, una sola vez: sus sistemas ({@link SystemPlacer}), estrellas, planetas y lunas
 * ({@link BodyGenerator}), el planeta natal ({@link HomePlanet}) y la garantía de recursos
 * ({@link ResourceGuarantee}); se copia girado en cada sector inicial, así todos son iguales;</li>
 * <li>los demás sectores, cada uno con su azar;</li>
 * <li>nombres y rutas ({@link LaneBuilder}).</li>
 * </ol>
 */
public final class GalaxyGenerator {

    /** Margen alrededor de los sectores, en unidades de mapa. */
    static final double MARGIN = 600;

    /** Nombres para repartir (se barajan con la semilla; si se acaban, se numeran). */
    public record Names(List<String> sectors, List<String> systems) {
    }

    private GalaxyGenerator() {
    }

    public static GeneratedGalaxy generate(PlaceCatalog c, String templateCode, int players, long seed, Names names) {
        GalaxyTemplate g = c.galaxy(templateCode)
                .orElseThrow(() -> new IllegalArgumentException("No existe la plantilla de galaxia " + templateCode));
        if (players < g.getMinPlayers() || players > g.getMaxPlayers()) {
            throw new IllegalArgumentException(g.getName() + " es para " + g.getMinPlayers() + "–"
                    + g.getMaxPlayers() + " jugadores, no " + players + ".");
        }
        Random rng = new Random(seed);
        List<Sector> sectors = new ArrayList<>();
        SectorPlan.plan(c, g, players, rng).forEach(spec -> sectors.add(new Sector(spec)));
        SectorLayout.place(sectors, g.getShape(), rng);

        Map<String, Integer> startRichness = null;
        for (Sector s : sectors) {
            if (s.spec.role() == SectorRole.PLAYER_START) {
                startRichness = startRichness == null ? richness(c, s.spec.typeCode(), rng) : startRichness;
                s.richness = startRichness;
            } else {
                s.richness = richness(c, s.spec.typeCode(), rng);
            }
        }
        List<Sys> startTemplate = null;
        for (Sector s : sectors) {
            if (s.spec.role() == SectorRole.PLAYER_START) {
                if (startTemplate == null) {
                    startTemplate = sectorSystems(c, s, rng);
                    addHome(c, g, startTemplate);
                    guarantee(c, startTemplate, s.richness, rng);
                }
                stamp(s, startTemplate, s.angle);
            }
        }
        for (Sector s : sectors) {
            if (s.spec.role() != SectorRole.PLAYER_START) {
                List<Sys> systems = sectorSystems(c, s, rng);
                guarantee(c, systems, s.richness, rng);
                stamp(s, systems, 0);
            }
        }
        NameDeck sectorNames = new NameDeck(names.sectors(), rng);
        NameDeck systemNames = new NameDeck(names.systems(), rng);
        for (Sector s : sectors) {
            s.name = sectorNames.next();
            s.systems.forEach(sys -> sys.name = systemNames.next());
        }
        return freeze(seed, g, sectors, lanes(g, sectors, rng));
    }

    // ---------- Piezas ----------

    /** Riqueza del tipo de sector por familia, variada al azar hasta su % de variación (al menos 1). */
    static Map<String, Integer> richness(PlaceCatalog c, String sectorType, Random rng) {
        int variation = c.sector(sectorType).map(SectorType::getRichnessVariationPercent).orElse(0);
        Map<String, Integer> out = new LinkedHashMap<>();
        for (String family : c.codes(PlaceKind.FAMILY)) {
            double base = c.weight(WeightTable.SECTOR_RICHNESS, sectorType, family);
            double factor = 1 + (rng.nextDouble() * 2 - 1) * variation / 100.0;
            out.put(family, Math.max(1, (int) Math.round((base > 0 ? base : 100) * factor)));
        }
        return out;
    }

    /** Sistemas de un sector, en coordenadas relativas a su centro, con sus planetas. */
    private static List<Sys> sectorSystems(PlaceCatalog c, Sector s, Random rng) {
        SectorType type = c.sector(s.spec.typeCode()).orElseThrow();
        int count = Math.max(1, Picks.between(type.getMinSystems(), type.getMaxSystems(), rng));
        List<Point> spots = SystemPlacer.place(count, rng);
        Map<String, Double> stars = PlaceOdds.shares(c, WeightTable.SECTOR_STARS, type.getCode());
        List<Sys> out = new ArrayList<>();
        for (Point p : spots) {
            String starCode = stars.isEmpty() ? c.stars().get(0).getCode() : Picks.pick(stars, rng);
            StarType star = c.star(starCode).orElseThrow();
            Sys sys = new Sys(starCode, star.getSolarEnergyPercent(), p.x(), p.y());
            sys.planets.addAll(BodyGenerator.planets(c, star, s.richness, rng));
            out.add(sys);
        }
        return out;
    }

    /** El planeta natal sustituye al de la órbita central del sistema más cercano al centro del sector. */
    private static void addHome(PlaceCatalog c, GalaxyTemplate g, List<Sys> systems) {
        Sys best = systems.get(0);
        for (Sys s : systems) {
            if (Math.hypot(s.x, s.y) < Math.hypot(best.x, best.y)) {
                best = s;
            }
        }
        best.planets.set(best.planets.size() / 2, HomePlanet.build(c, g));
    }

    private static void guarantee(PlaceCatalog c, List<Sys> systems, Map<String, Integer> richness, Random rng) {
        systems.forEach(s -> ResourceGuarantee.ensure(c, s, richness, rng));
    }

    /** Pone los sistemas en el sector: girados (el sector inicial mira siempre igual al centro) y desplazados. */
    private static void stamp(Sector s, List<Sys> systems, double angle) {
        for (Sys template : systems) {
            Sys sys = template.copy();
            Point p = Geometry.rotate(template.x, template.y, angle);
            sys.x = s.x + p.x();
            sys.y = s.y + p.y();
            s.systems.add(sys);
        }
    }

    private static List<Lane> lanes(GalaxyTemplate g, List<Sector> sectors, Random rng) {
        List<Point> points = new ArrayList<>();
        List<List<Integer>> bySector = new ArrayList<>();
        for (Sector s : sectors) {
            List<Integer> ids = new ArrayList<>();
            for (Sys sys : s.systems) {
                ids.add(points.size());
                points.add(new Point(Math.round(sys.x), Math.round(sys.y)));
            }
            bySector.add(ids);
        }
        LaneBuilder lanes = new LaneBuilder(points);
        bySector.forEach(ids -> lanes.intraSector(ids, g.getExtraRoutesPercent()));
        List<Point> centers = sectors.stream().map(s -> new Point(s.x, s.y)).toList();
        for (int[] pair : LaneBuilder.sectorNeighbors(centers, SectorLayout.SPACING)) {
            int count = Picks.between(g.getMinInterSectorRoutes(), g.getMaxInterSectorRoutes(), rng);
            lanes.interSector(bySector.get(pair[0]), bySector.get(pair[1]), count);
        }
        return lanes.lanes();
    }

    /** Pasa el mapa de trabajo al resultado fijo, con las coordenadas desde (0, 0). */
    private static GeneratedGalaxy freeze(long seed, GalaxyTemplate g, List<Sector> sectors, List<Lane> lanes) {
        double pad = SystemPlacer.RADIUS + MARGIN;
        double minX = sectors.stream().mapToDouble(s -> s.x).min().orElse(0) - pad;
        double minY = sectors.stream().mapToDouble(s -> s.y).min().orElse(0) - pad;
        double maxX = sectors.stream().mapToDouble(s -> s.x).max().orElse(0) + pad;
        double maxY = sectors.stream().mapToDouble(s -> s.y).max().orElse(0) + pad;
        List<SectorSpot> sectorSpots = new ArrayList<>();
        List<SystemSpot> systemSpots = new ArrayList<>();
        List<Body> bodies = new ArrayList<>();
        for (int si = 0; si < sectors.size(); si++) {
            Sector s = sectors.get(si);
            sectorSpots.add(new SectorSpot(s.name, s.spec.typeCode(), s.spec.role(), s.spec.zone(),
                    (int) Math.round(s.x - minX), (int) Math.round(s.y - minY), Collections.unmodifiableMap(new LinkedHashMap<>(s.richness))));
            for (Sys sys : s.systems) {
                int systemIndex = systemSpots.size();
                systemSpots.add(new SystemSpot(si, sys.name, sys.starTypeCode, sys.solarEnergyPercent,
                        (int) Math.round(sys.x - minX), (int) Math.round(sys.y - minY)));
                for (int o = 0; o < sys.planets.size(); o++) {
                    Work.Body p = sys.planets.get(o);
                    String planetName = sys.name + " " + NameDeck.roman(o + 1);
                    int planetIndex = bodies.size();
                    bodies.add(body(p, systemIndex, -1, o + 1, planetName));
                    for (int m = 0; m < p.moons.size(); m++) {
                        bodies.add(body(p.moons.get(m), systemIndex, planetIndex, m + 1,
                                planetName + " " + (char) ('a' + m)));
                    }
                }
            }
        }
        return new GeneratedGalaxy(seed, g.getCode(), (int) Math.round(maxX - minX), (int) Math.round(maxY - minY),
                List.copyOf(sectorSpots), List.copyOf(systemSpots), lanes, List.copyOf(bodies));
    }

    private static Body body(Work.Body b, int system, int parent, int orbit, String name) {
        List<District> districts = new ArrayList<>();
        for (int i = 0; i < b.districts.size(); i++) {
            Work.District d = b.districts.get(i);
            districts.add(new District(i + 1, List.copyOf(d.kinds), List.copyOf(d.sources)));
        }
        return new Body(system, parent, orbit, name, b.typeCode, b.sizeCode, b.habitabilityPercent, b.home,
                List.copyOf(b.traits), List.copyOf(districts));
    }
}
