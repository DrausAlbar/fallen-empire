package com.microgames.fallenempire.admin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.ColonyBuildingRepository;
import com.microgames.fallenempire.colony.ColonyConstructionRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.economy.catalog.ProductionBuildingRepository;
import com.microgames.fallenempire.game.rules.ImperialCalendar;
import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.DistrictKindRepository;

/**
 * Pestaña Economía → Construcciones de la herramienta: el catálogo de lo que se construye en las colonias (paso 4.3),
 * con su validación. No se borra lo que ya está construido o en obras.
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

    private final ConstructionTypeRepository types;
    private final ProductionBuildingRepository buildings;
    private final DistrictKindRepository districtKinds;
    private final ColonyBuildingRepository built;
    private final ColonyConstructionRepository queued;
    private final FleetShipClassRepository classes;

    public AdminConstructionService(ConstructionTypeRepository types, ProductionBuildingRepository buildings,
                                    DistrictKindRepository districtKinds, ColonyBuildingRepository built,
                                    ColonyConstructionRepository queued, FleetShipClassRepository classes) {
        this.classes = classes;
        this.types = types;
        this.buildings = buildings;
        this.districtKinds = districtKinds;
        this.built = built;
        this.queued = queued;
    }

    public record Option(String value, String label) {
    }

    /** Una construcción para la página: sus valores, si se usa y lo que tarda el nivel 1 en el calendario. */
    public record Row(String code, String name, String kind, String kindLabel, String productionBuilding,
                      boolean extraction, String districts, int maxLevel, int buildSeconds, String buildTime,
                      int costCredits, int energy, int storage, int housing, int jobs, String notes, boolean used,
                      String defenseClass, int defenseUnits) {
    }

    /** La página; {@code defenseClasses}: las clases estáticas (velocidad 0) que pueden poner en combate las defensas. */
    public record Page(List<Row> rows, List<Option> kinds, List<Option> buildings, List<Option> districts,
                       String nextCode, List<Option> defenseClasses) {
    }

    @Transactional(readOnly = true)
    public Page page() {
        List<Row> rows = types.findAllByOrderByCode().stream().map(t -> new Row(t.getCode(), t.getName(),
                t.getKind().name(), t.getKind().getLabel(), t.getProductionBuilding(), t.isExtraction(),
                t.getDistricts(), t.getMaxLevel(), t.getBuildSeconds(), ImperialCalendar.duration(t.getBuildSeconds()),
                t.getCostCredits(), t.getEnergy(), t.getStorage(), t.getHousing(), t.getJobs(), t.getNotes(),
                built.existsByTypeCode(t.getCode()) || queued.existsByTypeCode(t.getCode()), t.getDefenseClass(),
                t.getDefenseUnits())).toList();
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
        return new Page(rows, kinds, blds, dists, nextCode(rows.stream().map(Row::code).toList()), statics);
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
        String building = form.getOrDefault("productionBuilding", "").trim();
        boolean extraction = "true".equals(form.get("extraction")) || "on".equals(form.get("extraction"));
        if (kind == ConstructionKind.PRODUCTION && buildings.findByCode(building).isEmpty()) {
            errors.add("Una construcción de producción necesita su edificio de producción.");
        }
        if (kind != null && kind != ConstructionKind.PRODUCTION && (!building.isEmpty() || extraction)) {
            errors.add("Solo las de producción llevan edificio de producción o extracción.");
        }
        String districts = districts(form, errors);
        int maxLevel = number(form, "maxLevel", "Nivel máximo", 1, MAX_LEVEL, errors);
        int seconds = number(form, "buildSeconds", "Tiempo del nivel 1 (s)", MIN_SECONDS, MAX_SECONDS, errors);
        int credits = number(form, "costCredits", "Coste del nivel 1", 0, MAX_CREDITS, errors);
        int energy = number(form, "energy", "Energía por nivel", -MAX_ENERGY, MAX_ENERGY, errors);
        int storage = number(form, "storage", "Almacén por nivel", 0, MAX_STORAGE, errors);
        int housing = number(form, "housing", "Población por nivel", 0, MAX_HOUSING, errors);
        int jobs = form.containsKey("jobs") ? number(form, "jobs", "Puestos de trabajo por nivel", 0, MAX_HOUSING, errors)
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
        t.setProductionBuilding(kind == ConstructionKind.PRODUCTION ? building : "");
        t.setExtraction(extraction);
        t.setDistricts(districts);
        t.setMaxLevel(maxLevel);
        t.setBuildSeconds(seconds);
        t.setCostCredits(credits);
        t.setEnergy(energy);
        t.setStorage(storage);
        t.setHousing(housing);
        t.setJobs(jobs);
        t.setDefenseClass(kind == ConstructionKind.DEFENSE ? defenseClass : "");
        t.setDefenseUnits(kind == ConstructionKind.DEFENSE ? defenseUnits : 0);
        t.setNotes(notes);
        types.save(t);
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
        return List.of();
    }

    private static ConstructionKind parseKind(String v, List<String> errors) {
        try {
            return ConstructionKind.valueOf(v);
        } catch (IllegalArgumentException | NullPointerException e) {
            errors.add("La clase de construcción no existe.");
            return null;
        }
    }

    /** Los distritos marcados (casillas "district_XXX"), en el orden del catálogo, separados por comas. */
    private String districts(Map<String, String> form, List<String> errors) {
        Set<String> valid = new TreeSet<>();
        districtKinds.findAll().stream().map(DistrictKind::getCode).forEach(valid::add);
        valid.add(ConstructionType.ORBITAL);
        valid.add(ConstructionType.ANY_DISTRICT);
        List<String> chosen = valid.stream().filter(d -> form.containsKey("district_" + d)).toList();
        if (chosen.isEmpty()) {
            errors.add("Marca al menos un distrito donde se construye.");
        }
        return String.join(",", chosen);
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
