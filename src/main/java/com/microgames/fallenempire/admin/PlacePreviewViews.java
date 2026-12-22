package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceFamily;
import com.microgames.fallenempire.map.catalog.GalaxyTemplate;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceKind;
import com.microgames.fallenempire.map.catalog.RichnessLevel;
import com.microgames.fallenempire.map.catalog.StarType;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Body;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Lane;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.SectorSpot;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.SystemSpot;
import com.microgames.fallenempire.map.generation.MapMetrics;
import com.microgames.fallenempire.map.generation.MapMetrics.ResourceShare;
import com.microgames.fallenempire.map.generation.MapMetrics.StartFairness;

/**
 * Vista previa de un mapa de muestra en la pestaña Lugares (docs/plan-colonias.md 1.6): recuento, dibujo y tablas de
 * equidad de los inicios ({@link MapMetrics#fairness}), reparto de recursos, sectores, estrellas y planetas.
 */
final class PlacePreviewViews {

    /** Qué es "cerca" de un planeta natal, en saltos. */
    static final int NEARBY_JUMPS = 3;
    /** Radio del círculo de un sector en el dibujo (algo mayor que el de sus sistemas). */
    static final int SECTOR_RADIUS = 1150;
    static final int SYSTEM_RADIUS = 85;
    static final int HOME_RADIUS = 130;
    static final int LABEL_GAP = 90;
    /** Una fuente normal rinde 100 %: el rendimiento se cuenta en fuentes normales. */
    static final double NORMAL_YIELD = 100.0;

    private PlacePreviewViews() {
    }

    static PlaceViews.Preview preview(PlaceCatalog c, List<PlaceViews.Option> templates, GalaxyTemplate g, int players,
                                      GeneratedGalaxy map, long millis) {
        List<PlaceViews.Table> tables = List.of(fairness(map), resources(c, map), sectors(c, map), stars(c, map),
                planets(c, map));
        return new PlaceViews.Preview(templates, g.getCode(), players, g.getMinPlayers(), g.getMaxPlayers(), List.of(),
                stats(map, millis), drawing(c, map), tables);
    }

    static PlaceViews.Preview failed(List<PlaceViews.Option> templates, GalaxyTemplate g, int players,
                                     List<String> problems) {
        return new PlaceViews.Preview(templates, g == null ? "" : g.getCode(), players,
                g == null ? 0 : g.getMinPlayers(), g == null ? 0 : g.getMaxPlayers(), problems, List.of(), null,
                List.of());
    }

    // ---------- Recuento ----------

    static List<PlaceViews.Stat> stats(GeneratedGalaxy map, long millis) {
        long inter = map.lanes().stream().filter(Lane::interSector).count();
        long moons = map.bodies().stream().filter(Body::isMoon).count();
        long districts = map.bodies().stream().mapToLong(b -> b.districts().size()).sum();
        long sources = map.bodies().stream().flatMap(b -> b.districts().stream()).mapToLong(d -> d.sources().size())
                .sum();
        return List.of(stat("Sectores", map.sectors().size()), stat("Sistemas", map.systems().size()),
                new PlaceViews.Stat("Rutas (entre sectores)", map.lanes().size() + " (" + inter + ")"),
                stat("Planetas", map.bodies().size() - moons), stat("Lunas", moons), stat("Distritos", districts),
                stat("Fuentes", sources), new PlaceViews.Stat("Generado en", millis + " ms"));
    }

    private static PlaceViews.Stat stat(String label, long value) {
        return new PlaceViews.Stat(label, String.valueOf(value));
    }

    // ---------- Dibujo ----------

    static PlaceViews.MapView drawing(PlaceCatalog c, GeneratedGalaxy map) {
        List<PlaceViews.MapSector> sectors = new ArrayList<>();
        for (SectorSpot s : map.sectors()) {
            sectors.add(new PlaceViews.MapSector(s.name(), s.role().name().toLowerCase(), s.x(), s.y(), SECTOR_RADIUS,
                    s.y() - SECTOR_RADIUS - LABEL_GAP));
        }
        List<PlaceViews.MapLane> lanes = new ArrayList<>();
        for (Lane l : map.lanes()) {
            SystemSpot a = map.systems().get(l.a());
            SystemSpot b = map.systems().get(l.b());
            lanes.add(new PlaceViews.MapLane(a.x(), a.y(), b.x(), b.y(), l.interSector()));
        }
        List<PlaceViews.MapSystem> systems = new ArrayList<>();
        for (int i = 0; i < map.systems().size(); i++) {
            SystemSpot s = map.systems().get(i);
            List<Body> bodies = bodiesOf(map, i);
            boolean home = bodies.stream().anyMatch(Body::home);
            String color = c.star(s.starTypeCode()).map(StarType::getColor).orElse("#FFFFFF");
            systems.add(new PlaceViews.MapSystem(s.name(), s.x(), s.y(), home ? HOME_RADIUS : SYSTEM_RADIUS, color,
                    home, title(c, s, bodies)));
        }
        return new PlaceViews.MapView(map.width(), map.height(), sectors, lanes, systems);
    }

    /** "Vela · Amarilla", y un renglón por cuerpo: órbita, tipo, tamaño y fuentes. */
    static String title(PlaceCatalog c, SystemSpot s, List<Body> bodies) {
        StringBuilder out = new StringBuilder(s.name()).append(" · ").append(c.name(PlaceKind.STAR, s.starTypeCode()));
        for (Body b : bodies) {
            out.append('\n').append(b.isMoon() ? "   luna " : "").append(b.name()).append(": ")
                    .append(c.name(PlaceKind.PLANET, b.typeCode())).append(", ")
                    .append(c.name(PlaceKind.SIZE, b.sizeCode()).toLowerCase())
                    .append(b.home() ? " (natal)" : "").append(" — ")
                    .append(b.districts().stream().flatMap(d -> d.sources().stream())
                            .map(src -> resourceName(c, src.resourceCode())).distinct()
                            .collect(Collectors.joining(", ")));
        }
        return out.toString();
    }

    private static List<Body> bodiesOf(GeneratedGalaxy map, int system) {
        return map.bodies().stream().filter(b -> b.system() == system).toList();
    }

    // ---------- Tablas ----------

    /** Equidad de los inicios: lo de dentro es igual (son copias); cambia lo de alrededor. */
    static PlaceViews.Table fairness(GeneratedGalaxy map) {
        List<StartFairness> starts = MapMetrics.fairness(map, NEARBY_JUMPS);
        List<PlaceViews.Row> rows = new ArrayList<>();
        for (StartFairness f : starts) {
            rows.add(row(map.sectors().get(f.sector()).name(), String.valueOf(f.territory()),
                    sourcesText(f.territoryYield()), String.valueOf(f.nearby()), jumps(f.toHome()),
                    jumps(f.toCore()), jumps(f.toFaction())));
        }
        if (starts.size() > 1) {
            rows.add(row("Diferencia (máx. − mín.)", spread(starts, StartFairness::territory),
                    PlaceCatalogViews.decimal(spreadValue(starts, StartFairness::territoryYield) / NORMAL_YIELD),
                    spread(starts, StartFairness::nearby), spread(starts, StartFairness::toHome),
                    spread(starts, StartFairness::toCore), spread(starts, StartFairness::toFaction)));
        }
        return new PlaceViews.Table("Equidad de los inicios",
                "Los sectores iniciales son copias, así que lo de dentro es igual; esto mide lo de alrededor. "
                        + "Territorio: sistemas a menos saltos de su planeta natal que de cualquier otro (los empates "
                        + "no cuentan). Fuentes: rendimiento de las fuentes de su territorio, en fuentes normales. "
                        + "Cerca: sistemas a " + NEARBY_JUMPS + " saltos o menos. Cuanto menor sea la diferencia, más "
                        + "justo es el mapa.",
                List.of("Inicio", "Territorio", "Fuentes en su territorio", "Sistemas cerca", "Saltos al natal más "
                        + "cercano", "Saltos al núcleo", "Saltos a una facción"), rows);
    }

    static PlaceViews.Table resources(PlaceCatalog c, GeneratedGalaxy map) {
        Map<String, ResourceShare> shares = MapMetrics.resources(map);
        int all = shares.values().stream().mapToInt(ResourceShare::sources).sum();
        List<String> head = new ArrayList<>(List.of("Recurso", "Familia", "Fuentes", "Parte", "Rendimiento medio"));
        c.richness().forEach(r -> head.add(r.getName()));
        List<PlaceViews.Row> rows = new ArrayList<>();
        for (Resource r : c.extractable()) {
            ResourceShare s = shares.get(r.getCode());
            List<String> cells = new ArrayList<>(List.of(r.getName(), familyName(r),
                    String.valueOf(s == null ? 0 : s.sources()),
                    s == null || all == 0 ? "0 %" : PlaceCatalogViews.percent((double) s.sources() / all),
                    s == null || s.sources() == 0 ? "—" : Math.round((double) s.totalYield() / s.sources()) + " %"));
            for (RichnessLevel level : c.richness()) {
                cells.add(String.valueOf(s == null ? 0 : s.byRichness().getOrDefault(level.getCode(), 0)));
            }
            rows.add(new PlaceViews.Row("", r.getCode(), cells));
        }
        return new PlaceViews.Table("Reparto de recursos",
                "Fuentes de cada recurso extraíble en todo el mapa, su parte del total, su rendimiento medio y "
                        + "cuántas salen de cada nivel de riqueza.", head, rows);
    }

    static PlaceViews.Table sectors(PlaceCatalog c, GeneratedGalaxy map) {
        Map<String, List<String>> families = familyResources(c);
        List<String> head = new ArrayList<>(List.of("Sector", "Papel", "Tipo", "Sistemas", "Planetas", "Lunas"));
        c.families().forEach(f -> head.add(f.getName()));
        List<PlaceViews.Row> rows = new ArrayList<>();
        for (int i = 0; i < map.sectors().size(); i++) {
            SectorSpot s = map.sectors().get(i);
            int sector = i;
            List<Integer> systems = new ArrayList<>();
            for (int k = 0; k < map.systems().size(); k++) {
                if (map.systems().get(k).sector() == sector) {
                    systems.add(k);
                }
            }
            long planets = map.bodies().stream().filter(b -> systems.contains(b.system()) && !b.isMoon()).count();
            long moons = map.bodies().stream().filter(b -> systems.contains(b.system()) && b.isMoon()).count();
            Map<String, Integer> yields = MapMetrics.sectorYield(map, sector);
            List<String> cells = new ArrayList<>(List.of(s.name(), s.role().getLabel(),
                    c.name(PlaceKind.SECTOR, s.typeCode()), String.valueOf(systems.size()), String.valueOf(planets),
                    String.valueOf(moons)));
            for (ResourceFamily f : c.families()) {
                int yield = families.getOrDefault(f.getCode(), List.of()).stream()
                        .mapToInt(r -> yields.getOrDefault(r, 0)).sum();
                cells.add(s.richness().getOrDefault(f.getCode(), 0) + " % · " + sourcesText(yield));
            }
            rows.add(new PlaceViews.Row("", String.valueOf(i), cells));
        }
        return new PlaceViews.Table("Sectores",
                "Por familia: la riqueza del sector (la de su tipo con su variación) y el rendimiento de sus fuentes, "
                        + "en fuentes normales.", head, rows);
    }

    static PlaceViews.Table stars(PlaceCatalog c, GeneratedGalaxy map) {
        Map<String, Integer> count = new LinkedHashMap<>();
        c.stars().forEach(s -> count.put(s.getCode(), 0));
        map.systems().forEach(s -> count.merge(s.starTypeCode(), 1, Integer::sum));
        return counts("Estrellas", "Sistemas", c, PlaceKind.STAR, count, map.systems().size());
    }

    static PlaceViews.Table planets(PlaceCatalog c, GeneratedGalaxy map) {
        Map<String, Integer> count = new LinkedHashMap<>();
        c.planets().forEach(p -> count.put(p.getCode(), 0));
        map.bodies().forEach(b -> count.merge(b.typeCode(), 1, Integer::sum));
        return counts("Planetas y lunas", "Cuerpos", c, PlaceKind.PLANET, count, map.bodies().size());
    }

    private static PlaceViews.Table counts(String title, String what, PlaceCatalog c, PlaceKind kind,
                                           Map<String, Integer> count, int total) {
        List<PlaceViews.Row> rows = new ArrayList<>();
        count.forEach((code, n) -> rows.add(row(c.name(kind, code), String.valueOf(n),
                total == 0 ? "0 %" : PlaceCatalogViews.percent((double) n / total))));
        return new PlaceViews.Table(title, "", List.of("Tipo", what, "Parte"), rows);
    }

    // ---------- Piezas ----------

    private static PlaceViews.Row row(String... cells) {
        return new PlaceViews.Row("", cells[0], List.of(cells));
    }

    private static String jumps(int jumps) {
        return jumps == MapMetrics.UNREACHABLE ? "—" : String.valueOf(jumps);
    }

    private static String sourcesText(int yield) {
        return PlaceCatalogViews.decimal(yield / NORMAL_YIELD);
    }

    private static String spread(List<StartFairness> starts, ToIntFunction<StartFairness> value) {
        return String.valueOf(spreadValue(starts, value));
    }

    private static int spreadValue(List<StartFairness> starts, ToIntFunction<StartFairness> value) {
        int max = starts.stream().mapToInt(value).max().orElse(0);
        int min = starts.stream().mapToInt(value).min().orElse(0);
        return max - min;
    }

    private static String familyName(Resource r) {
        return r.getFamily() == null ? "—" : r.getFamily().getName();
    }

    private static String resourceName(PlaceCatalog c, String code) {
        return c.extractable().stream().filter(r -> r.getCode().equals(code)).map(Resource::getName).findFirst()
                .orElse(code);
    }

    private static Map<String, List<String>> familyResources(PlaceCatalog c) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (ResourceFamily f : c.families()) {
            out.put(f.getCode(), c.extractable(f.getCode()).stream().map(Resource::getCode).toList());
        }
        return out;
    }
}
