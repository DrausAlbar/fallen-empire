package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import com.microgames.fallenempire.map.catalog.GalaxyTemplate;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceCatalogCheck;
import com.microgames.fallenempire.map.catalog.PlaceKind;
import com.microgames.fallenempire.map.catalog.PlaceOdds;
import com.microgames.fallenempire.map.catalog.PlanetType;
import com.microgames.fallenempire.map.catalog.SectorType;
import com.microgames.fallenempire.map.catalog.StarType;
import com.microgames.fallenempire.map.catalog.Urbanizability;
import com.microgames.fallenempire.map.catalog.WeightTable;

/**
 * Vistas de la pestaña Lugares sin base de datos: el resumen con la cascada de probabilidades (qué sale en cada nivel,
 * contado en promedio) y las tablas de porcentajes editables con la parte de cada celda.
 */
final class PlaceCatalogViews {

    private static final Locale ES = Locale.forLanguageTag("es-ES");

    private PlaceCatalogViews() {
    }

    // ---------- Resumen ----------

    static PlaceViews.Summary summary(PlaceCatalog c) {
        List<PlaceViews.Stat> stats = List.of(
                new PlaceViews.Stat("Plantillas de galaxia", String.valueOf(c.galaxies().size())),
                new PlaceViews.Stat("Tipos de sector", String.valueOf(c.sectors().size())),
                new PlaceViews.Stat("Tipos de estrella", String.valueOf(c.stars().size())),
                new PlaceViews.Stat("Tipos de planeta", String.valueOf(c.planets().size())),
                new PlaceViews.Stat("Rasgos", String.valueOf(c.traits().size())),
                new PlaceViews.Stat("Recursos extraíbles", String.valueOf(c.extractable().size())));
        return new PlaceViews.Summary(PlaceCatalogCheck.problems(c), stats,
                List.of(galaxies(c), sectors(c), stars(c), planets(c), sources(c)));
    }

    private static PlaceViews.Table galaxies(PlaceCatalog c) {
        List<PlaceViews.Row> rows = new ArrayList<>();
        for (GalaxyTemplate g : c.galaxies()) {
            rows.add(new PlaceViews.Row(PlaceKind.GALAXY.getSlug(), g.getCode(), List.of(g.getName(),
                    g.getMinPlayers() + "–" + g.getMaxPlayers(),
                    g.getMinNeutralSectors() + "–" + g.getMaxNeutralSectors(),
                    shares(c, PlaceKind.SECTOR, PlaceOdds.neutralSectors(c, g.getCode())),
                    g.getFactionZones() + (g.isImperialCore() ? " + núcleo" : ""),
                    c.name(PlaceKind.PLANET, g.getHomePlanetType()) + " " + c.name(PlaceKind.SIZE,
                            g.getHomePlanetSize()).toLowerCase(ES) + ", " + c.name(PlaceKind.RICHNESS,
                            g.getHomeRichness()).toLowerCase(ES))));
        }
        return new PlaceViews.Table("Galaxias", "Cuántos sectores de cada clase tiene la galaxia y cómo es el "
                + "planeta natal (sus distritos los fija la plantilla).", List.of("Plantilla", "Jugadores",
                "Neutrales", "Mezcla de neutrales", "Zonas de facción", "Planeta natal"), rows);
    }

    /** Lo que sale en cada tipo de sector: sistemas, planetas y la parte de cada tipo de planeta. */
    private static PlaceViews.Table sectors(PlaceCatalog c) {
        List<String> planets = c.columns(WeightTable.STAR_PLANETS);
        List<String> head = new ArrayList<>(List.of("Tipo de sector", "Papel", "Sistemas", "Planetas por sistema",
                "Planetas por sector", "Habitables"));
        planets.forEach(p -> head.add(c.name(PlaceKind.PLANET, p)));
        List<PlaceViews.Row> rows = new ArrayList<>();
        for (SectorType s : c.sectors()) {
            double perSystem = PlaceOdds.planetsPerSystem(c, s.getCode());
            double systems = (s.getMinSystems() + s.getMaxSystems()) / 2.0;
            List<String> cells = new ArrayList<>(List.of(s.getName(), s.getRole().getLabel(),
                    s.getMinSystems() + "–" + s.getMaxSystems(), decimal(perSystem), decimal(perSystem * systems),
                    percent(PlaceOdds.habitableInSector(c, s.getCode()))));
            Map<String, Double> share = PlaceOdds.planetsInSector(c, s.getCode());
            planets.forEach(p -> cells.add(percent(share.getOrDefault(p, 0.0))));
            rows.add(new PlaceViews.Row(PlaceKind.SECTOR.getSlug(), s.getCode(), cells));
        }
        return new PlaceViews.Table("Sectores: qué planetas salen", "Estrellas del sector × planetas de cada "
                + "estrella, pesando más las estrellas con más planetas. Sin contar las lunas. Habitables: parte de los "
                + "planetas, sin contar los rasgos.", head, rows);
    }

    private static PlaceViews.Table stars(PlaceCatalog c) {
        List<String> planets = c.columns(WeightTable.STAR_PLANETS);
        List<String> head = new ArrayList<>(List.of("Tipo de estrella", "Planetas", "Energía solar"));
        planets.forEach(p -> head.add(c.name(PlaceKind.PLANET, p)));
        List<PlaceViews.Row> rows = new ArrayList<>();
        for (StarType s : c.stars()) {
            List<String> cells = new ArrayList<>(List.of(s.getName(), s.getMinPlanets() + "–" + s.getMaxPlanets(),
                    s.getSolarEnergyPercent() + " %"));
            Map<String, Double> share = PlaceOdds.shares(c, WeightTable.STAR_PLANETS, s.getCode());
            planets.forEach(p -> cells.add(percent(share.getOrDefault(p, 0.0))));
            rows.add(new PlaceViews.Row(PlaceKind.STAR.getSlug(), s.getCode(), cells));
        }
        return new PlaceViews.Table("Estrellas: qué planetas tienen", "Parte de cada tipo de planeta alrededor de "
                + "cada estrella.", head, rows);
    }

    /** Cada tipo de planeta: distritos medios, parte de cada terreno y de cada urbanizabilidad. */
    private static PlaceViews.Table planets(PlaceCatalog c) {
        List<String> kinds = c.codes(PlaceKind.DISTRICT);
        List<String> head = new ArrayList<>(List.of("Tipo de planeta", "Habitable", "Distritos medios",
                "Lunas medias"));
        kinds.forEach(k -> head.add(c.name(PlaceKind.DISTRICT, k)));
        for (Urbanizability u : Urbanizability.values()) {
            head.add("Urb. " + u.getLabel().toLowerCase());
        }
        List<PlaceViews.Row> rows = new ArrayList<>();
        for (PlanetType p : c.planets()) {
            List<String> cells = new ArrayList<>(List.of(p.getName(), percent(PlaceOdds.habitableChance(c, p.getCode())),
                    decimal(PlaceOdds.averageDistricts(c, p.getCode())), decimal(PlaceOdds.averageMoons(p))));
            Map<String, Double> chance = PlaceOdds.districtKinds(c, p.getCode());
            kinds.forEach(k -> cells.add(percent(chance.getOrDefault(k, 0.0))));
            Map<Urbanizability, Double> urban = PlaceOdds.urbanizability(c, p.getCode());
            for (Urbanizability u : Urbanizability.values()) {
                cells.add(percent(urban.getOrDefault(u, 0.0)));
            }
            rows.add(new PlaceViews.Row(PlaceKind.PLANET.getSlug(), p.getCode(), cells));
        }
        return new PlaceViews.Table("Planetas: terrenos", "Parte de los distritos de cada terreno y de cada "
                + "urbanizabilidad, según los climas que le salen. Habitable: probabilidad de serlo, con las órbitas en las "
                + "que aparece y sin contar los rasgos.", head, rows);
    }

    /** Fuentes medias de cada familia por planeta: de dónde sale cada cosa. */
    private static PlaceViews.Table sources(PlaceCatalog c) {
        List<String> families = c.codes(PlaceKind.FAMILY);
        List<String> head = new ArrayList<>(List.of("Tipo de planeta"));
        families.forEach(f -> head.add(c.name(PlaceKind.FAMILY, f)));
        head.add("Recurso más probable");
        List<PlaceViews.Row> rows = new ArrayList<>();
        for (PlanetType p : c.planets()) {
            List<String> cells = new ArrayList<>(List.of(p.getName()));
            Map<String, Double> count = PlaceOdds.sourcesByFamily(c, p.getCode());
            families.forEach(f -> cells.add(decimal(count.getOrDefault(f, 0.0))));
            cells.add(c.name(PlaceKind.RESOURCE, topResource(c, p.getCode())));
            rows.add(new PlaceViews.Row(PlaceKind.PLANET.getSlug(), p.getCode(), cells));
        }
        return new PlaceViews.Table("Planetas: yacimientos por familia", "Yacimientos medios de cada familia en un planeta "
                + "de ese tipo. La riqueza de cada uno la pone el sector; el generador se asegura de que cada "
                + "sistema tenga todos los recursos.", head, rows);
    }

    private static String topResource(PlaceCatalog c, String planet) {
        return PlaceOdds.sourcesByResource(c, planet).entrySet().stream()
                .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("—");
    }

    // ---------- Tablas de porcentajes ----------

    static PlaceViews.Matrix matrix(PlaceCatalog c, WeightTable table) {
        List<PlaceViews.Option> columns = c.columns(table).stream()
                .map(col -> new PlaceViews.Option(col, c.name(table.getColumns(), col))).toList();
        List<PlaceViews.MatrixRow> rows = new ArrayList<>();
        for (String row : c.rows(table)) {
            Map<String, Double> share = table.getMode() == WeightTable.Mode.WEIGHT
                    ? PlaceOdds.shares(c, table, row) : Map.of();
            double total = 0;
            List<PlaceViews.Cell> cells = new ArrayList<>();
            for (PlaceViews.Option col : columns) {
                double v = c.weight(table, row, col.value());
                total += v;
                String shown = table.getMode() == WeightTable.Mode.WEIGHT && v > 0
                        ? percent(share.getOrDefault(col.value(), 0.0)) : "";
                boolean blank = table.getMode() == WeightTable.Mode.FACTOR ? !c.has(table, row, col.value()) : v == 0;
                cells.add(new PlaceViews.Cell(cellKey(row, col.value()), blank ? "" : plain(v), shown));
            }
            String totalText = table.getMode() == WeightTable.Mode.WEIGHT ? number(total) : "";
            rows.add(new PlaceViews.MatrixRow(row, c.name(table.getRows(), row), cells, totalText));
        }
        return new PlaceViews.Matrix(table.name(), table.getLabel(), table.getHelp(), modeHelp(table.getMode()),
                columns, rows);
    }

    static String cellKey(String row, String column) {
        return "w|" + row + "|" + column;
    }

    private static String modeHelp(WeightTable.Mode mode) {
        return switch (mode) {
            case WEIGHT -> "Pesos relativos: cuenta la parte de cada uno en su fila (debajo, en %). Vacío = 0.";
            case PERCENT -> "Probabilidad de 0 a 100, independiente en cada columna. Vacío = 0.";
            case RICHNESS -> "Riqueza en % (100 = normal). No puede faltar ninguna.";
            case FACTOR -> "Multiplicador en % (100 = no cambia; 0 = nunca). Vacío = 100.";
        };
    }

    // ---------- Formato ----------

    private static String shares(PlaceCatalog c, PlaceKind kind, Map<String, Double> shares) {
        if (shares.isEmpty()) {
            return "—";
        }
        return shares.entrySet().stream().map(e -> c.name(kind, e.getKey()) + " " + percent(e.getValue()))
                .collect(Collectors.joining(", "));
    }

    static String percent(double share) {
        double p = share * 100;
        return (p > 0 && p < 1 ? String.format(ES, "%.1f", p) : String.format(ES, "%.0f", p)) + " %";
    }

    static String decimal(double v) {
        return String.format(ES, "%.1f", v);
    }

    /** Valor para un campo del formulario: punto decimal y sin decimales sobrantes (40, 12.5). */
    static String plain(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    /** Número para leer: coma decimal y sin decimales sobrantes (40, 12,5). */
    static String number(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v).replace('.', ',');
    }
}
