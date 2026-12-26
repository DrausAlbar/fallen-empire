package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import com.microgames.fallenempire.map.GalaxyService;
import com.microgames.fallenempire.map.generation.GalaxyGenerator;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.admin.PlaceFields.Field;
import com.microgames.fallenempire.admin.PlaceFields.Range;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceFamily;
import com.microgames.fallenempire.economy.catalog.ResourceFamilyRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.DistrictKindRepository;
import com.microgames.fallenempire.map.catalog.DistrictRules;
import com.microgames.fallenempire.map.catalog.DistrictZone;
import com.microgames.fallenempire.map.catalog.DistrictZoneRepository;
import com.microgames.fallenempire.map.catalog.GalaxyTemplate;
import com.microgames.fallenempire.map.catalog.GalaxyTemplateRepository;
import com.microgames.fallenempire.map.catalog.HomeLayout;
import com.microgames.fallenempire.map.catalog.OrbitBand;
import com.microgames.fallenempire.map.catalog.OrbitBandRepository;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceCatalogCheck;
import com.microgames.fallenempire.map.catalog.PlaceEntry;
import com.microgames.fallenempire.map.catalog.PlaceKind;
import com.microgames.fallenempire.map.catalog.PlaceOdds;
import com.microgames.fallenempire.map.catalog.PlaceWeight;
import com.microgames.fallenempire.map.catalog.PlaceWeightRepository;
import com.microgames.fallenempire.map.catalog.PlanetSize;
import com.microgames.fallenempire.map.catalog.PlanetSizeRepository;
import com.microgames.fallenempire.map.catalog.PlanetType;
import com.microgames.fallenempire.map.catalog.PlanetTypeRepository;
import com.microgames.fallenempire.map.catalog.RichnessLevel;
import com.microgames.fallenempire.map.catalog.RichnessLevelRepository;
import com.microgames.fallenempire.map.catalog.SectorType;
import com.microgames.fallenempire.map.catalog.SectorTypeRepository;
import com.microgames.fallenempire.map.catalog.StarType;
import com.microgames.fallenempire.map.catalog.StarTypeRepository;
import com.microgames.fallenempire.map.catalog.TraitTarget;
import com.microgames.fallenempire.map.catalog.TraitType;
import com.microgames.fallenempire.map.catalog.TraitTypeRepository;
import com.microgames.fallenempire.map.catalog.WeightTable;

/**
 * Pestaña Lugares de la herramienta: el catálogo de lugares (plantillas de galaxia, tipos de sector, estrella, planeta,
 * tamaños, distritos, rasgos, riqueza y familias de recursos) y sus tablas de porcentajes. Cada catálogo se edita con
 * el mismo formulario, montado con sus campos ({@link PlaceFields}); una ficha que otra nombra no se borra, y al borrar
 * una se borran sus porcentajes.
 */
@Service
public class AdminPlaceService {

    private static final Pattern COLOR = Pattern.compile("#[0-9A-Fa-f]{6}");
    private static final double MAX_WEIGHT = 1000;

    private final PlaceWeightRepository weights;
    private final ResourceFamilyRepository families;
    private final ResourceRepository resources;
    private final Map<PlaceKind, Kind<?>> kinds = new EnumMap<>(PlaceKind.class);

    public AdminPlaceService(GalaxyTemplateRepository galaxies, SectorTypeRepository sectors,
                             StarTypeRepository stars, OrbitBandRepository orbits, PlanetTypeRepository planets,
                             PlanetSizeRepository sizes, DistrictKindRepository districts,
                             DistrictZoneRepository zones,
                             TraitTypeRepository traits,
                             RichnessLevelRepository richness, PlaceWeightRepository weights,
                             ResourceFamilyRepository families, ResourceRepository resources) {
        this.weights = weights;
        this.families = families;
        this.resources = resources;
        entry(PlaceKind.GALAXY, galaxies, GalaxyTemplate::new, PlaceFields.GALAXY, PlaceFields.GALAXY_RANGES,
                "La configuración general del mapa: cuántos sectores de cada clase y el planeta natal. La semilla "
                        + "de cada mapa no se ve: se guarda con la partida.");
        entry(PlaceKind.SECTOR, sectors, SectorType::new, PlaceFields.SECTOR, PlaceFields.SECTOR_RANGES,
                "Cada tipo de sector decide qué estrellas tiene, cuántos sistemas y su riqueza por familia.");
        entry(PlaceKind.STAR, stars, StarType::new, PlaceFields.STAR, PlaceFields.STAR_RANGES,
                "Cada tipo de estrella decide qué planetas tiene su sistema, cuántos, su energía solar y su franja "
                        + "habitable (las órbitas templadas).");
        entry(PlaceKind.ORBIT, orbits, OrbitBand::new, PlaceFields.ORBIT, List.of(),
                "Zona de cada órbita según su distancia a la franja habitable de la estrella: cambia cuántos planetas "
                        + "son habitables, qué planetas salen y qué climas tienen.");
        entry(PlaceKind.PLANET, planets, PlanetType::new, PlaceFields.PLANET, PlaceFields.PLANET_RANGES,
                "Cada tipo de planeta decide si puede ser habitable, sus tamaños, sus climas, qué terrenos le son "
                        + "típicos, los recursos de sus yacimientos y sus rasgos.");
        entry(PlaceKind.SIZE, sizes, PlanetSize::new, PlaceFields.SIZE, List.of(),
                "El tamaño fija la base de distritos del planeta.");
        entry(PlaceKind.DISTRICT, districts, DistrictKind::new, PlaceFields.DISTRICT, PlaceFields.DISTRICT_RANGES,
                "Terreno de un distrito: fija sus cupos, cambia su urbanizabilidad, dice qué edificios admite (en la "
                        + "ficha de cada edificio) y qué yacimientos trae. Cuántos salen: los pesos de cada clima y lo "
                        + "típico que es en cada tipo de planeta.");
        entry(PlaceKind.ZONE, zones, DistrictZone::new, PlaceFields.ZONE, List.of(),
                "Cada distrito tiene un clima, que decide sus terrenos y pone su urbanizabilidad de partida, y hasta "
                        + DistrictRules.MAX_FEATURES + " características (costa, suelo fértil…). Desbloquean, bloquean o "
                        + "cambian edificios.");
        entry(PlaceKind.TRAIT, traits, TraitType::new, PlaceFields.TRAIT, List.of(),
                "Rasgos que pueden salir en un planeta; su probabilidad está en la página de cada tipo de planeta.");
        entry(PlaceKind.RICHNESS, richness, RichnessLevel::new, PlaceFields.RICHNESS, List.of(),
                "Lo que ve el jugador de cada fuente (estrellas) y cuánto rinde.");
        kinds.put(PlaceKind.FAMILY, new Kind<>(PlaceKind.FAMILY, families, ResourceFamily::new,
                ResourceFamily::getCode, ResourceFamily::getName, ResourceFamily::setName, ResourceFamily::getNotes,
                ResourceFamily::setNotes, List.<Field<ResourceFamily>>of(), List.of(),
                "La riqueza de los sectores va por familia y cada terreno dice de qué familias son sus yacimientos. "
                        + "La familia de cada recurso se elige en su ficha (Recursos y recetas)."));
    }

    // ---------- Lectura ----------

    @Transactional(readOnly = true)
    public PlaceCatalog catalog() {
        return PlaceCatalog.builder().galaxies(rows(PlaceKind.GALAXY, GalaxyTemplate.class))
                .sectors(rows(PlaceKind.SECTOR, SectorType.class)).stars(rows(PlaceKind.STAR, StarType.class))
                .orbits(rows(PlaceKind.ORBIT, OrbitBand.class)).planets(rows(PlaceKind.PLANET, PlanetType.class))
                .sizes(rows(PlaceKind.SIZE, PlanetSize.class)).districts(rows(PlaceKind.DISTRICT, DistrictKind.class))
                .zones(rows(PlaceKind.ZONE, DistrictZone.class)).traits(rows(PlaceKind.TRAIT, TraitType.class))
                .richness(rows(PlaceKind.RICHNESS, RichnessLevel.class)).families(families.findAll())
                .resources(resources.findAll()).weights(weights.findAll()).build();
    }

    /**
     * Vista previa: genera un mapa de muestra con una semilla al azar (cada visita, uno distinto) para la plantilla y
     * las plazas pedidas (por defecto, la primera plantilla y su máximo de jugadores).
     */
    @Transactional(readOnly = true)
    public PlaceViews.Preview preview(String templateCode, Integer players) {
        PlaceCatalog c = catalog();
        List<PlaceViews.Option> templates = c.galaxies().stream().map(g -> new PlaceViews.Option(g.getCode(),
                g.getName())).toList();
        if (c.galaxies().isEmpty()) {
            return PlacePreviewViews.failed(templates, null, 0, List.of("No hay ninguna plantilla de galaxia."));
        }
        GalaxyTemplate g = c.galaxy(templateCode == null ? "" : templateCode).orElse(c.galaxies().get(0));
        int n = players == null ? g.getMaxPlayers()
                : Math.max(g.getMinPlayers(), Math.min(g.getMaxPlayers(), players));
        long start = System.nanoTime();
        try {
            GeneratedGalaxy map = GalaxyGenerator.generate(c, g.getCode(), n, ThreadLocalRandom.current().nextLong(),
                    GalaxyService.NAMES);
            return PlacePreviewViews.preview(c, templates, g, n, map, (System.nanoTime() - start) / 1_000_000);
        } catch (RuntimeException e) {
            List<String> problems = new ArrayList<>(List.of("No se pudo generar el mapa: " + e.getMessage()));
            problems.addAll(PlaceCatalogCheck.problems(c));
            return PlacePreviewViews.failed(templates, g, n, problems);
        }
    }

    @Transactional(readOnly = true)
    public PlaceViews.Summary summary() {
        return PlaceCatalogViews.summary(catalog());
    }

    /** Catálogos que se editan aquí, con su número de fichas. */
    @Transactional(readOnly = true)
    public List<PlaceViews.Nav> nav() {
        List<PlaceViews.Nav> out = new ArrayList<>();
        for (Kind<?> k : kinds.values()) {
            out.add(new PlaceViews.Nav(k.kind().getSlug(), k.kind().getLabel(), icon(k.kind()),
                    (int) k.repo().count()));
        }
        return out;
    }

    /** Página de un catálogo; null si no se edita aquí. */
    @Transactional(readOnly = true)
    public PlaceViews.KindPage page(PlaceKind kind) {
        Kind<?> k = kind == null ? null : kinds.get(kind);
        return k == null ? null : page(k, catalog());
    }

    // ---------- Edición ----------

    /** Ficha nueva; devuelve los errores (vacío si se guardó). */
    @Transactional
    public List<String> create(PlaceKind kind, Map<String, String> form) {
        Kind<?> k = kinds.get(kind);
        return k == null ? List.of("No existe ese catálogo.") : save(k, null, form);
    }

    @Transactional
    public List<String> save(PlaceKind kind, String code, Map<String, String> form) {
        Kind<?> k = kinds.get(kind);
        if (k == null) {
            return List.of("No existe ese catálogo.");
        }
        return saveExisting(k, code, form);
    }

    @Transactional
    public List<String> delete(PlaceKind kind, String code) {
        Kind<?> k = kinds.get(kind);
        return k == null ? List.of("No existe ese catálogo.") : delete(k, code);
    }

    /** Guarda una tabla de porcentajes entera (claves w|fila|columna); con un error no guarda nada. */
    @Transactional
    public List<String> saveWeights(WeightTable table, Map<String, String> form) {
        PlaceCatalog c = catalog();
        List<String> errors = new ArrayList<>();
        boolean factor = table.getMode() == WeightTable.Mode.FACTOR;
        Map<String, Double> values = new LinkedHashMap<>();
        for (String row : c.rows(table)) {
            for (String col : c.columns(table)) {
                String key = PlaceCatalogViews.cellKey(row, col);
                String raw = form.getOrDefault(key, "").trim().replace(',', '.');
                double v = 0;
                if (raw.isEmpty() && factor) {
                    values.put(row + "|" + col, null); // sin dato: ×1
                    continue;
                }
                if (!raw.isEmpty()) {
                    try {
                        v = Double.parseDouble(raw);
                    } catch (NumberFormatException e) {
                        errors.add(cellName(c, table, row, col) + ": \"" + raw + "\" no es un número.");
                        continue;
                    }
                }
                double max = table.getMode() == WeightTable.Mode.PERCENT ? 100 : MAX_WEIGHT;
                if (v < 0 || v > max || Double.isNaN(v)) {
                    errors.add(cellName(c, table, row, col) + ": tiene que ir de 0 a " + (int) max + ".");
                }
                values.put(row + "|" + col, v);
            }
        }
        if (!errors.isEmpty()) {
            return errors;
        }
        Map<String, PlaceWeight> existing = new HashMap<>();
        weights.findAll().stream().filter(w -> w.getTable() == table)
                .forEach(w -> existing.put(w.getRowCode() + "|" + w.getColumnCode(), w));
        for (Map.Entry<String, Double> e : values.entrySet()) {
            PlaceWeight w = existing.get(e.getKey());
            if (e.getValue() == null) {
                if (w != null) {
                    weights.delete(w);
                }
                continue;
            }
            double v = e.getValue();
            if (w != null && v == 0 && !factor) {
                weights.delete(w);
            } else if (w != null && w.getValue() != v) {
                w.setValue(v);
                weights.save(w);
            } else if (w == null && (v != 0 || factor)) {
                String[] rc = e.getKey().split("\\|", 2);
                weights.save(new PlaceWeight(table, rc[0], rc[1], v));
            }
        }
        return List.of();
    }

    // ---------- Piezas: catálogos ----------

    /**
     * Un catálogo para el editor: su repositorio, cómo se crea una ficha, sus campos comunes (código, nombre, notas)
     * y los suyos, sus intervalos y la ayuda de su página.
     */
    private record Kind<T>(PlaceKind kind, JpaRepository<T, Long> repo, BiFunction<String, String, T> create,
                           Function<T, String> code, Function<T, String> name, BiConsumer<T, String> setName,
                           Function<T, String> notes, BiConsumer<T, String> setNotes, List<Field<T>> fields,
                           List<Range> ranges, String help) {
    }

    private <T extends PlaceEntry> void entry(PlaceKind kind, JpaRepository<T, Long> repo,
                                              BiFunction<String, String, T> create, List<Field<T>> fields,
                                              List<Range> ranges, String help) {
        kinds.put(kind, new Kind<>(kind, repo, create, PlaceEntry::getCode, PlaceEntry::getName, PlaceEntry::setName,
                PlaceEntry::getNotes, PlaceEntry::setNotes, fields, ranges, help));
    }

    private <T> List<T> rows(PlaceKind kind, Class<T> type) {
        return kinds.get(kind).repo().findAll().stream().map(type::cast).toList();
    }

    private static String icon(PlaceKind kind) {
        return switch (kind) {
            case GALAXY -> "fa-solid fa-hurricane";
            case SECTOR -> "fa-solid fa-border-all";
            case STAR -> "fa-solid fa-sun";
            case ORBIT -> "fa-solid fa-circle-notch";
            case PLANET -> "fa-solid fa-earth-americas";
            case SIZE -> "fa-solid fa-up-right-and-down-left-from-center";
            case DISTRICT -> "fa-solid fa-mountain-sun";
            case ZONE -> "fa-solid fa-cloud-sun";
            case TRAIT -> "fa-solid fa-tags";
            case RICHNESS -> "fa-solid fa-star";
            case FAMILY -> "fa-solid fa-gem";
            case RESOURCE -> "fa-solid fa-cubes";
        };
    }

    // ---------- Piezas: página ----------

    private <T> PlaceViews.KindPage page(Kind<T> k, PlaceCatalog c) {
        List<T> list = new ArrayList<>(k.repo().findAll());
        list.sort((a, b) -> k.code().apply(a).compareTo(k.code().apply(b)));
        List<PlaceViews.EntryView> entries = new ArrayList<>();
        for (T e : list) {
            String code = k.code().apply(e);
            entries.add(new PlaceViews.EntryView(code, k.name().apply(e), k.notes().apply(e),
                    fieldViews(k, e, c), facts(k.kind(), code, c), PlaceCatalogCheck.usages(c, k.kind(), code)));
        }
        T blank = k.create().apply(nextCode(k), "");
        PlaceViews.EntryView blankView = new PlaceViews.EntryView(nextCode(k), "", "", fieldViews(k, blank, c), "",
                List.of());
        List<PlaceViews.Matrix> matrices = new ArrayList<>();
        for (WeightTable t : WeightTable.values()) {
            if (t.getRows() == k.kind()) {
                matrices.add(PlaceCatalogViews.matrix(c, t));
            }
        }
        return new PlaceViews.KindPage(k.kind().getSlug(), k.kind().getLabel(), k.kind().getSingular(), k.help(),
                entries, blankView, matrices);
    }

    private static <T> List<PlaceViews.FieldView> fieldViews(Kind<T> k, T e, PlaceCatalog c) {
        List<PlaceViews.FieldView> out = new ArrayList<>();
        for (Field<T> f : k.fields()) {
            String value = Objects.requireNonNullElse(f.get().apply(e), "");
            List<PlaceViews.Option> options = new ArrayList<>();
            f.fixed().forEach(o -> options.add(new PlaceViews.Option(o.value(), o.label())));
            if (f.ref() != null) {
                for (String code : c.codes(f.ref())) {
                    if (!(k.kind() == f.ref() && code.equals(k.code().apply(e)))) {
                        options.add(new PlaceViews.Option(code, c.name(f.ref(), code)));
                    }
                }
            }
            List<String> selected = f.type() == PlaceFields.Type.CODES ? DistrictKind.codes(value) : List.of(value);
            out.add(new PlaceViews.FieldView(f.key(), f.label(), f.type().name(), f.help(), value, selected, options,
                    f.min(), f.max(), f.optional()));
        }
        return out;
    }

    /** Resumen de una ficha en su cabecera: lo que más se mira sin abrirla. */
    private static String facts(PlaceKind kind, String code, PlaceCatalog c) {
        return switch (kind) {
            case FAMILY -> c.extractable(code).size() + " recursos: " + String.join(", ",
                    c.extractable(code).stream().map(Resource::getName).toList());
            case PLANET -> "Distritos medios " + PlaceCatalogViews.decimal(
                    PlaceOdds.averageDistricts(c, code));
            case SECTOR -> "Planetas por sistema " + PlaceCatalogViews.decimal(
                    PlaceOdds.planetsPerSystem(c, code));
            default -> "";
        };
    }

    private static String cellName(PlaceCatalog c, WeightTable t, String row, String col) {
        return c.name(t.getRows(), row) + " / " + c.name(t.getColumns(), col);
    }

    // ---------- Piezas: guardar y borrar ----------

    private <T> List<String> saveExisting(Kind<T> k, String code, Map<String, String> form) {
        T e = find(k, code);
        return e == null ? List.of("No existe " + code + ".") : save(k, e, form);
    }

    /** Valida todo el formulario y, si no hay errores, guarda (ficha nueva si e es null). */
    private <T> List<String> save(Kind<T> k, T e, Map<String, String> form) {
        PlaceCatalog c = catalog();
        String code = e == null ? nextCode(k) : k.code().apply(e);
        List<String> errors = new ArrayList<>();
        String name = form.getOrDefault("name", "").trim();
        String notes = form.getOrDefault("notes", "").trim();
        if (name.isEmpty()) {
            errors.add("Falta el nombre.");
        } else if (name.length() > PlaceEntry.MAX_NAME) {
            errors.add("El nombre no puede pasar de " + PlaceEntry.MAX_NAME + " caracteres.");
        } else if (k.repo().findAll().stream().anyMatch(x -> !k.code().apply(x).equals(code)
                && k.name().apply(x).equalsIgnoreCase(name))) {
            errors.add("Ya hay otra ficha llamada " + name + ".");
        }
        if (notes.length() > PlaceEntry.MAX_NOTES) {
            errors.add("Las notas no pueden pasar de " + PlaceEntry.MAX_NOTES + " caracteres.");
        }
        Map<String, String> values = new LinkedHashMap<>();
        for (Field<T> f : k.fields()) {
            values.put(f.key(), parse(f, k, code, form, c, errors));
        }
        for (Range r : k.ranges()) {
            Integer min = asInt(values.get(r.minKey()));
            Integer max = asInt(values.get(r.maxKey()));
            if (min != null && max != null && min > max) {
                errors.add("El mínimo de " + r.label() + " no puede pasar del máximo.");
            }
        }
        errors.addAll(kindChecks(k.kind(), code, values, c));
        if (!errors.isEmpty()) {
            return errors;
        }
        T target = e == null ? k.create().apply(code, name) : e;
        k.setName().accept(target, name);
        k.setNotes().accept(target, notes);
        for (Field<T> f : k.fields()) {
            f.set().accept(target, values.get(f.key()));
        }
        k.repo().save(target);
        return List.of();
    }

    /** Lee un campo del formulario como texto ya válido; si no vale, apunta el error y devuelve null. */
    private static <T> String parse(Field<T> f, Kind<T> k, String code, Map<String, String> form, PlaceCatalog c,
                                    List<String> errors) {
        String raw = form.getOrDefault(f.key(), "").trim();
        switch (f.type()) {
            case NUMBER -> {
                try {
                    int v = Integer.parseInt(raw);
                    if (v < f.min() || v > f.max()) {
                        errors.add(f.label() + ": tiene que ir de " + f.min() + " a " + f.max() + ".");
                        return null;
                    }
                    return String.valueOf(v);
                } catch (NumberFormatException ex) {
                    errors.add(f.label() + ": tiene que ser un número entero.");
                    return null;
                }
            }
            case BOOL -> {
                return String.valueOf("true".equals(raw) || "on".equals(raw));
            }
            case COLOR -> {
                if (!COLOR.matcher(raw).matches()) {
                    errors.add(f.label() + ": tiene que ser un color #RRGGBB.");
                    return null;
                }
                return raw.toUpperCase();
            }
            case SELECT -> {
                boolean known = f.ref() != null ? c.exists(f.ref(), raw)
                        : f.fixed().stream().anyMatch(o -> o.value().equals(raw));
                if (raw.isEmpty() && f.optional()) {
                    return "";
                }
                if (!known) {
                    errors.add(f.label() + ": elige una opción.");
                    return null;
                }
                return raw;
            }
            case CODES -> {
                List<String> chosen = new ArrayList<>();
                for (String option : c.codes(f.ref())) {
                    if (form.containsKey(f.key() + "|" + option) && !(k.kind() == f.ref() && option.equals(code))) {
                        chosen.add(option);
                    }
                }
                return String.join(",", chosen);
            }
            case TEXT -> {
                if (raw.length() > f.max()) {
                    errors.add(f.label() + ": como mucho " + f.max() + " letras.");
                    return null;
                }
                return raw;
            }
            default -> {
                return raw;
            }
        }
    }

    /** Reglas que dependen de varios campos o de otras fichas. */
    private static List<String> kindChecks(PlaceKind kind, String code, Map<String, String> v, PlaceCatalog c) {
        List<String> out = new ArrayList<>();
        if (kind == PlaceKind.TRAIT && TraitTarget.FAMILY_RICHNESS.name().equals(v.get("target"))
                && (v.get("family") == null || v.get("family").isEmpty())) {
            out.add("Un rasgo que cambia la riqueza de una familia tiene que decir cuál.");
        }
        if (kind == PlaceKind.TRAIT && TraitTarget.ZONE_CHANCE.name().equals(v.get("target"))
                && (v.get("zone") == null || v.get("zone").isEmpty())) {
            out.add("Un rasgo que cambia la probabilidad de una característica tiene que decir cuál.");
        }
        if (kind == PlaceKind.DISTRICT && v.get("fixedClimate") != null && !v.get("fixedClimate").isEmpty()
                && !c.zone(v.get("fixedClimate")).map(DistrictZone::isClimate).orElse(false)) {
            out.add("El clima fijo de un terreno tiene que ser un clima, no una característica.");
        }
        if (kind == PlaceKind.DISTRICT && v.get("fixedFeature") != null && !v.get("fixedFeature").isEmpty()
                && c.zone(v.get("fixedFeature")).map(DistrictZone::isClimate).orElse(true)) {
            out.add("La característica fija de un terreno no puede ser un clima.");
        }
        if (kind == PlaceKind.GALAXY && v.get("homeDistricts") != null) {
            HomeLayout.problems(c, v.get("homeDistricts")).forEach(p -> out.add("Distritos del natal: " + p + "."));
        }
        if (kind == PlaceKind.STAR && isInt(v.get("habitableFrom")) && isInt(v.get("habitableTo"))) {
            int from = Integer.parseInt(v.get("habitableFrom"));
            int to = Integer.parseInt(v.get("habitableTo"));
            if ((from == 0) != (to == 0) || from > to) {
                out.add("La franja habitable va de una órbita a otra igual o mayor (0 y 0 = sin franja).");
            }
        }
        return out;
    }

    private static boolean isInt(String s) {
        return s != null && s.matches("-?\\d+");
    }

    private <T> List<String> delete(Kind<T> k, String code) {
        T e = find(k, code);
        if (e == null) {
            return List.of("No existe " + code + ".");
        }
        List<String> usages = PlaceCatalogCheck.usages(catalog(), k.kind(), code);
        if (!usages.isEmpty()) {
            return List.of("No se puede borrar " + k.name().apply(e) + ": lo usa " + String.join(", ", usages) + ".");
        }
        List<PlaceWeight> gone = weights.findAll().stream()
                .filter(w -> (w.getTable().getRows() == k.kind() && w.getRowCode().equals(code))
                        || (w.getTable().getColumns() == k.kind() && w.getColumnCode().equals(code)))
                .toList();
        weights.deleteAll(gone);
        k.repo().delete(e);
        return List.of();
    }

    private static <T> T find(Kind<T> k, String code) {
        return k.repo().findAll().stream().filter(x -> k.code().apply(x).equals(code)).findFirst().orElse(null);
    }

    /** Siguiente código libre: prefijo y el número más alto más uno (EST09). */
    private static <T> String nextCode(Kind<T> k) {
        String prefix = k.kind().getPrefix();
        int max = 0;
        for (T e : k.repo().findAll()) {
            String code = k.code().apply(e);
            if (code.startsWith(prefix)) {
                try {
                    max = Math.max(max, Integer.parseInt(code.substring(prefix.length())));
                } catch (NumberFormatException ex) {
                    // código sin número: no cuenta
                }
            }
        }
        return prefix + String.format("%0" + k.kind().getDigits() + "d", max + 1);
    }

    private static Integer asInt(String s) {
        try {
            return s == null ? null : Integer.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
