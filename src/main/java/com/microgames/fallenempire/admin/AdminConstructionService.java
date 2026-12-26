package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.ColonyBuildingRepository;
import com.microgames.fallenempire.colony.ColonyConstructionRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionCategory;
import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionModifier;
import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;
import com.microgames.fallenempire.colony.catalog.StorageSpace;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.economy.catalog.ResourceScope;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.DistrictKindRepository;
import com.microgames.fallenempire.map.catalog.DistrictZone;
import com.microgames.fallenempire.map.catalog.DistrictZoneRepository;

/**
 * Pestaña Economía → Construcciones de la herramienta: el catálogo de lo que se construye en las colonias (paso 4.3),
 * con su árbol de enlaces ({@link ConstructionTree}), la ficha calculada de cada edificio ({@link ConstructionSheets}) y
 * su validación. No se borra lo que ya está construido o en obras.
 */
@Service
public class AdminConstructionService {

    static final Pattern CODE = Pattern.compile("[A-Z0-9]{2,10}");
    static final int MAX_LEVEL = 20;
    static final int MIN_SECONDS = 60;
    static final int MAX_SECONDS = 10_000_000;
    static final int MAX_CREDITS = 1_000_000;
    static final int MAX_ENERGY = 1000;
    static final int MAX_STORAGE = 1_000_000;
    static final int MAX_HOUSING = 100_000;
    static final int MAX_DEFENSE_UNITS = 100;
    static final int MAX_UPKEEP = 10_000;

    private final ConstructionTypeRepository types;
    private final ProductionBuildingRepository buildings;
    private final DistrictKindRepository districtKinds;
    private final DistrictZoneRepository zones;
    private final ColonyBuildingRepository built;
    private final ColonyConstructionRepository queued;
    private final FleetShipClassRepository classes;
    private final ConstructionModifierRepository modifiers;
    private final ResourceRepository resources;
    private final ConstructionSheets sheets;

    public AdminConstructionService(ConstructionTypeRepository types, ProductionBuildingRepository buildings,
                                    DistrictKindRepository districtKinds, ColonyBuildingRepository built,
                                    ColonyConstructionRepository queued, FleetShipClassRepository classes,
                                    DistrictZoneRepository zones, ConstructionModifierRepository modifiers,
                                    ResourceRepository resources, ConstructionSheets sheets) {
        this.sheets = sheets;
        this.modifiers = modifiers;
        this.resources = resources;
        this.classes = classes;
        this.zones = zones;
        this.types = types;
        this.buildings = buildings;
        this.districtKinds = districtKinds;
        this.built = built;
        this.queued = queued;
    }

    public record Option(String value, String label) {
    }

    /** Una construcción para la página: sus valores, si se usa y lo que tarda el nivel 1 en el calendario;
     * {@code category}: la elegida (vacía = la automática, que se llama {@code automaticCategory}). */
    public record Row(String code, String name, String kind, String kindLabel, String productionBuilding,
                      boolean extraction, String districts, int maxLevel, int buildSeconds, String buildTime,
                      int costCredits, int energy, int storage, String storageSpace, boolean usesReserves, int housing, int jobs, String notes, boolean used,
                      String defenseClass, int defenseUnits, String requiredZones, int creditsPerLevel,
                      String excludedZones, boolean solar, boolean openAir, String extractionCoproduct, double extractionCoproductRatio, String ambientResource,
                      Map<String, Integer> modifiers, String upkeep, String category, String automaticCategory,
                      int districtProduction, String insteadOf) {
    }

    /** La página; {@code defenseClasses}: las clases estáticas (velocidad 0) que pueden poner en combate las defensas. */
    public record Page(List<Row> rows, List<Option> kinds, List<Option> buildings, List<Option> districts,
                       String nextCode, List<Option> defenseClasses, List<Option> zones, List<Option> effects,
                       List<Option> goods, List<ConstructionTree.Branch> tree, List<Option> categories,
                       List<Option> storageSpaces) {

        /** La construcción con ese código, o nulo. */
        public Row row(String code) {
            return rows.stream().filter(r -> r.code().equals(code)).findFirst().orElse(null);
        }
    }

    /** La ficha calculada de una construcción (categoría, lo que produce y su tabla de niveles). */
    @Transactional(readOnly = true)
    public Optional<ConstructionSheets.Sheet> sheet(String code) {
        return types.findByCode(code).map(t -> ConstructionSheets.sheet(t, sheets.production()));
    }

    /** El primer edificio del árbol (el que se abre al entrar), si hay alguno. */
    public static Optional<String> first(Page page) {
        return page.tree().stream().flatMap(b -> b.levels().stream()).flatMap(l -> l.entries().stream())
                .map(ConstructionTree.Entry::code).findFirst();
    }

    @Transactional(readOnly = true)
    public Page page() {
        List<ConstructionType> all = types.findAllByOrderByCode();
        ConstructionSheets.Production production = sheets.production();
        List<ConstructionTree.Branch> tree = ConstructionTree.of(all.stream()
                .map(t -> ConstructionSheets.entry(t, production)).toList());
        List<Row> rows = all.stream().map(t -> new Row(t.getCode(), t.getName(),
                t.getKind().name(), t.getKind().getLabel(), t.getProductionBuilding(), t.isExtraction(),
                t.getDistricts(), t.getMaxLevel(), t.getBuildSeconds(), ImperialCalendar.duration(t.getBuildSeconds()),
                t.getCostCredits(), t.getEnergy(), t.getStorage(), t.getStorageSpace().name(), t.isUsesReserves(), t.getHousing(), t.getJobs(), t.getNotes(),
                built.existsByTypeCode(t.getCode()) || queued.existsByTypeCode(t.getCode()), t.getDefenseClass(),
                t.getDefenseUnits(), t.getRequiredZones(), t.getCreditsPerLevel(), t.getExcludedZones(), t.isSolar(),
                t.isOpenAir(), t.getExtractionCoproduct(), t.getExtractionCoproductRatio(), t.getAmbientResource(),
                ConstructionVariantFields.byKey(modifiers.findByConstructionCode(t.getCode())),
                AdminEconomyService.number(t.getUpkeep()),
                t.getChosenCategory() == null ? "" : t.getChosenCategory().name(),
                ConstructionCategory.automatic(t).getLabel(), t.getDistrictProductionPercent(), t.getInsteadOf())).toList();
        List<Option> kinds = Arrays.stream(ConstructionKind.values()).map(k -> new Option(k.name(), k.getLabel()))
                .toList();
        List<Option> blds = buildings.findAll().stream()
                .sorted((a, b) -> a.getCode().compareTo(b.getCode()))
                .map(b -> new Option(b.getCode(), b.getCode() + " · " + b.getName())).toList();
        List<Option> dists = new ArrayList<>();
        districtKinds.findAll().stream().sorted((a, b) -> a.getCode().compareTo(b.getCode()))
                .forEach(d -> dists.add(new Option(d.getCode(), d.getName())));
        dists.add(new Option(ConstructionType.ORBITAL, "Orbital"));
        dists.add(new Option(ConstructionType.ANY_DISTRICT, "Cualquier distrito natural"));
        List<Option> statics = classes.findAllByOrderById().stream().filter(sc -> sc.getSpeed() <= 0)
                .map(sc -> new Option(sc.getCode(), sc.getName() + " (" + sc.getCode() + ")")).toList();
        List<Option> zoneOptions = new ArrayList<>();
        zones.findAll().stream().sorted((a, b) -> a.getCode().compareTo(b.getCode()))
                .forEach(z -> zoneOptions.add(new Option(z.getCode(), z.getName())));
        districtKinds.findAll().stream().sorted((a, b) -> a.getCode().compareTo(b.getCode()))
                .forEach(d -> zoneOptions.add(new Option(d.getCode(), d.getName() + " (terreno)")));
        List<Option> effects = Arrays.stream(ModifierEffect.values()).map(e -> new Option(e.name(), e.getLabel()))
                .toList();
        List<Option> goods = resources.findAll().stream().filter(r -> r.getScope() == ResourceScope.GOOD)
                .sorted((a, b) -> a.getCode().compareTo(b.getCode()))
                .map(r -> new Option(r.getCode(), r.getCode() + " · " + r.getName())).toList();
        return new Page(rows, kinds, blds, dists, nextCode(rows.stream().map(Row::code).toList()), statics,
                zoneOptions, effects, goods, tree, Arrays.stream(ConstructionCategory.values())
                        .map(k -> new Option(k.name(), k.getLabel())).toList(),
                Arrays.stream(StorageSpace.values()).map(s -> new Option(s.name(), s.getLabel())).toList());
    }

    /** El siguiente código libre CONnn. */
    static String nextCode(List<String> codes) {
        int max = codes.stream().filter(c -> c.matches("CON\\d+")).mapToInt(c -> Integer.parseInt(c.substring(3)))
                .max().orElse(0);
        return String.format("CON%02d", max + 1);
    }

    /** Crea ({@code code} nulo; el código va en el formulario) o guarda una construcción. Devuelve los errores. */
    @Transactional
    public List<String> save(String code, Map<String, String> form) {
        boolean creating = code == null;
        String c = creating ? form.getOrDefault("code", "").trim().toUpperCase() : code;
        Optional<ConstructionType> existing = types.findByCode(c);
        List<String> errors = new ArrayList<>();
        if (creating && !CODE.matcher(c).matches()) {
            errors.add("El código: de 2 a 10 letras mayúsculas o cifras.");
        } else if (creating && existing.isPresent()) {
            errors.add("Ya hay una construcción con el código " + c + ".");
        } else if (!creating && existing.isEmpty()) {
            errors.add("La construcción " + c + " no existe.");
        }
        String name = form.getOrDefault("name", "").trim();
        if (name.isEmpty() || name.length() > ConstructionType.MAX_NAME) {
            errors.add("El nombre: entre 1 y " + ConstructionType.MAX_NAME + " caracteres.");
        } else if (types.findAll().stream().anyMatch(t -> t.getName().equalsIgnoreCase(name)
                && !t.getCode().equals(c))) {
            errors.add("Ya hay otra construcción llamada " + name + ".");
        }
        ConstructionKind kind = parseKind(form.get("kind"), errors);
        ConstructionCategory category = parseCategory(form.getOrDefault("category", ""), errors);
        String building = form.getOrDefault("productionBuilding", "").trim();
        boolean extraction = "true".equals(form.get("extraction")) || "on".equals(form.get("extraction"));
        if (kind == ConstructionKind.PRODUCTION && buildings.findByCode(building).isEmpty()) {
            errors.add("Una construcción de producción necesita su edificio de producción.");
        }
        if (kind != null && kind != ConstructionKind.PRODUCTION && (!building.isEmpty() || extraction)) {
            errors.add("Solo las de producción llevan edificio de producción o extracción.");
        }
        String districts = districts(form, errors);
        String requiredZones = requiredZones(form);
        int creditsPerLevel = form.containsKey("creditsPerLevel")
                ? number(form, "creditsPerLevel", "Créditos por nivel y turno", 0, MAX_CREDITS, errors) : 0;
        int maxLevel = number(form, "maxLevel", "Nivel máximo", 1, MAX_LEVEL, errors);
        int seconds = number(form, "buildSeconds", "Tiempo del nivel 1 (s)", MIN_SECONDS, MAX_SECONDS, errors);
        int credits = number(form, "costCredits", "Coste del nivel 1", 0, MAX_CREDITS, errors);
        int energy = number(form, "energy", "Energía por nivel", -MAX_ENERGY, MAX_ENERGY, errors);
        int storage = number(form, "storage", "Almacén por nivel", 0, MAX_STORAGE, errors);
        StorageSpace space = parseSpace(form.getOrDefault("storageSpace", StorageSpace.GENERAL.name()), errors);
        int housing = number(form, "housing", "Habitantes por nivel", 0, MAX_HOUSING, errors);
        int jobs = form.containsKey("jobs") ? number(form, "jobs", "Espacios de trabajo por nivel", 0,
                ConstructionType.MAX_WORK_SPACES, errors)
                : 0;
        String defenseClass = form.getOrDefault("defenseClass", "").trim();
        int defenseUnits = form.containsKey("defenseUnits")
                ? number(form, "defenseUnits", "Unidades de defensa por nivel", 0, MAX_DEFENSE_UNITS, errors) : 0;
        if (kind == ConstructionKind.DEFENSE && (defenseUnits < 1 || classes.findByCode(defenseClass)
                .filter(sc -> sc.getSpeed() <= 0).isEmpty())) {
            errors.add("Una defensa necesita su clase estática (velocidad 0) y al menos una unidad por nivel.");
        }
        if (kind != null && kind != ConstructionKind.DEFENSE && (!defenseClass.isEmpty() || defenseUnits > 0)) {
            errors.add("Solo las defensas llevan clase y unidades de defensa.");
        }
        List<String> zoneCodes = placeCodes();
        Set<String> goods = new TreeSet<>();
        resources.findAll().stream().filter(r -> r.getScope() == ResourceScope.GOOD).map(Resource::getCode)
                .forEach(goods::add);
        ConstructionVariantFields.Values variant = ConstructionVariantFields.read(c, form, zoneCodes, goods,
                requiredZones, extraction, errors);
        if (requiredZones.length() > ConstructionType.MAX_ZONES
                || variant.excludedZones().length() > ConstructionType.MAX_ZONES) {
            errors.add("Son demasiados climas, características o terrenos en una lista.");
        }
        String insteadOf = insteadOf(c, form, errors);
        Double upkeep = upkeep(form.getOrDefault("upkeep", ""), errors);
        String notes = form.getOrDefault("notes", "").trim();
        if (notes.length() > 500) {
            errors.add("Las notas: como mucho 500 caracteres.");
        }
        if (!errors.isEmpty()) {
            return errors;
        }
        ConstructionType t = existing.orElseGet(() -> new ConstructionType(c, name, kind));
        t.setName(name);
        t.setKind(kind);
        if (form.containsKey("category")) {
            t.setCategory(category);
        }
        t.setProductionBuilding(kind == ConstructionKind.PRODUCTION ? building : "");
        t.setExtraction(extraction);
        t.setDistricts(districts);
        t.setMaxLevel(maxLevel);
        t.setBuildSeconds(seconds);
        t.setCostCredits(credits);
        t.setEnergy(energy);
        t.setStorage(storage);
        if (form.containsKey("storageSpace")) {
            t.setStorageSpace(space);
        }
        t.setHousing(housing);
        t.setJobs(jobs);
        t.setDefenseClass(kind == ConstructionKind.DEFENSE ? defenseClass : "");
        t.setDefenseUnits(kind == ConstructionKind.DEFENSE ? defenseUnits : 0);
        t.setRequiredZones(requiredZones);
        t.setCreditsPerLevel(creditsPerLevel);
        t.setExcludedZones(variant.excludedZones());
        if (insteadOf != null) {
            t.setInsteadOf(insteadOf);
        }
        if (variant.solar() != null) {
            t.setSolar(variant.solar());
        }
        if (variant.openAir() != null) {
            t.setOpenAir(variant.openAir());
        }
        if (variant.usesReserves() != null) {
            t.setUsesReserves(variant.usesReserves());
        }
        if (variant.districtProduction() != null) {
            t.setDistrictProductionPercent(variant.districtProduction());
        }
        t.setExtractionCoproduct(variant.coproduct());
        t.setExtractionCoproductRatio(variant.coproduct().isEmpty() ? 0 : variant.coproductRatio());
        if (variant.ambientResource() != null) {
            t.setAmbientResource(variant.ambientResource());
        }
        if (form.containsKey("upkeep")) {
            t.setUpkeep(upkeep);
        }
        t.setNotes(notes);
        types.save(t);
        if (variant.modifiers() != null) {
            replaceModifiers(c, variant.modifiers());
        }
        return List.of();
    }

    @Transactional
    public List<String> delete(String code) {
        Optional<ConstructionType> t = types.findByCode(code);
        if (t.isEmpty()) {
            return List.of("La construcción " + code + " no existe.");
        }
        if (built.existsByTypeCode(code) || queued.existsByTypeCode(code)) {
            return List.of("No se puede borrar: hay colonias que la tienen construida o en obras.");
        }
        types.delete(t.get());
        replaceModifiers(code, List.of());
        return List.of();
    }

    private void replaceModifiers(String code, List<ConstructionModifier> fresh) {
        modifiers.deleteAll(modifiers.findByConstructionCode(code));
        modifiers.flush();
        modifiers.saveAll(fresh);
    }

    /** La construcción a la que sustituye (vacío: ninguna), o nulo si el formulario no lo trae. */
    private String insteadOf(String code, Map<String, String> form, List<String> errors) {
        String raw = form.get("insteadOf");
        if (raw == null) {
            return null;
        }
        String other = raw.trim();
        if (!other.isEmpty() && (other.equals(code) || types.findByCode(other).isEmpty())) {
            errors.add("La construcción a la que sustituye debe ser otra del catálogo.");
        }
        return other;
    }

    private static ConstructionKind parseKind(String v, List<String> errors) {
        try {
            return ConstructionKind.valueOf(v);
        } catch (IllegalArgumentException | NullPointerException e) {
            errors.add("La clase de construcción no existe.");
            return null;
        }
    }

    private static StorageSpace parseSpace(String v, List<String> errors) {
        try {
            return StorageSpace.valueOf(v);
        } catch (IllegalArgumentException e) {
            errors.add("Ese tipo de almacén no existe.");
            return null;
        }
    }

    /** La categoría elegida; vacía = automática (nulo). */
    private static ConstructionCategory parseCategory(String v, List<String> errors) {
        if (v.isBlank()) {
            return null;
        }
        try {
            return ConstructionCategory.valueOf(v);
        } catch (IllegalArgumentException e) {
            errors.add("La categoría no existe.");
            return null;
        }
    }

    /** Los terrenos marcados (casillas "district_XXX"), en el orden del catálogo, separados por comas. */
    private String districts(Map<String, String> form, List<String> errors) {
        Set<String> valid = new TreeSet<>();
        districtKinds.findAll().stream().map(DistrictKind::getCode).forEach(valid::add);
        valid.add(ConstructionType.ORBITAL);
        valid.add(ConstructionType.ANY_DISTRICT);
        List<String> chosen = valid.stream().filter(d -> form.containsKey("district_" + d)).toList();
        if (chosen.isEmpty()) {
            errors.add("Marca al menos un terreno donde se construye.");
        }
        String out = String.join(",", chosen);
        if (out.length() > ConstructionType.MAX_DISTRICTS) {
            errors.add("Son demasiados terrenos: marca «Cualquier distrito natural» y elige dónde no se construye.");
        }
        return out;
    }

    /** Climas y características y después terrenos: lo que una construcción puede pedir, no admitir o notar. */
    private List<String> placeCodes() {
        return Stream.concat(zones.findAll().stream().map(DistrictZone::getCode).sorted(),
                districtKinds.findAll().stream().map(DistrictKind::getCode).sorted()).toList();
    }

    /** Lo que pide su distrito (casillas "zone_XXX"), en el orden del catálogo; ninguna = cualquiera. */
    private String requiredZones(Map<String, String> form) {
        return String.join(",", placeCodes().stream().filter(z -> form.containsKey("zone_" + z)).toList());
    }

    /** Mantenimiento por nivel y pulso; vacío = automático (nulo). */
    private static Double upkeep(String raw, List<String> errors) {
        if (raw.isBlank()) {
            return null;
        }
        try {
            double v = Double.parseDouble(raw.trim().replace(',', '.'));
            if (v >= 0 && v <= MAX_UPKEEP) {
                return v;
            }
        } catch (NumberFormatException e) {
            // el mismo aviso que fuera de rango
        }
        errors.add("Mantenimiento por nivel y turno: vacío (automático) o un número entre 0 y " + MAX_UPKEEP + ".");
        return null;
    }

    private static int number(Map<String, String> form, String key, String label, int min, int max,
                              List<String> errors) {
        try {
            int v = Integer.parseInt(form.getOrDefault(key, "").trim());
            if (v < min || v > max) {
                errors.add(label + ": entre " + min + " y " + max + ".");
            }
            return v;
        } catch (NumberFormatException e) {
            errors.add(label + ": un número entero.");
            return 0;
        }
    }
}
