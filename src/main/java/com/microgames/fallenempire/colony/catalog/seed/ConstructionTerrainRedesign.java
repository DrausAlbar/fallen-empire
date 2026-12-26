package com.microgames.fallenempire.colony.catalog.seed;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionModifier;
import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;

/**
 * Pasa un catálogo de construcciones ya cargado al modelo de clima, terreno y urbanizabilidad (docs/diseno-distritos.md).
 * Una sola vez: mientras alguna construcción nombre un tipo de distrito antiguo (DISnn). Lo que el personal cambió se
 * respeta: solo se sustituyen los valores que siguen siendo los del borrador anterior; en una lista de distritos editada,
 * los códigos antiguos pasan a cualquier distrito natural. Las listas se cambian al final, para que un arranque
 * interrumpido lo repita entero.
 */
final class ConstructionTerrainRedesign {

    private static final String OLD_PREFIX = "DIS";
    /** Microgravedad, una característica que ya no existe: ahora son los asteroides, un terreno. */
    private static final String OLD_MICROGRAVITY = "ZON10";
    private static final String OLD_HABITAT_ZONES = "ZON01,ZON02,ZON03";
    private static final String OLD_FARM_NAME = "Granja / biofábrica";
    private static final String OLD_HYDROPONICS_NOTES =
            "Vegetal con agua y energía, sin zona fértil: la comida de gaseosos y cinturones.";
    /** Lo que perdían las viviendas en climas duros: ahora lo decide la urbanizabilidad. */
    private static final Map<String, Integer> OLD_HOUSING_MODIFIERS = Map.of(ConstructionVariantsBaseline.ARID, -30,
            ConstructionVariantsBaseline.FROZEN, -30, ConstructionVariantsBaseline.IRRADIATED, -50);
    private static final int OLD_FROZEN_FARMING = -30;

    /** Lista de distritos del borrador: códigos de construcción, los valores anteriores y el nuevo. */
    private record Draft(Set<String> codes, List<String> before, String after) {
    }

    private static final List<Draft> DRAFTS = List.of(
            new Draft(Set.of("CON01", "CON04"), List.of("DIS01,ORB"), ConstructionCatalogBaseline.ANY_ORBITAL),
            new Draft(Set.of("CON03"), List.of("DIS04,DIS01,ORB"), ConstructionCatalogBaseline.ANY_ORBITAL),
            new Draft(Set.of("CON10"), List.of("DIS01", "DIS02"), ConstructionCatalogBaseline.FARM_TERRAINS),
            new Draft(Set.of("CON11", "CON12", "CON13", "CON14", "CON16"), List.of("DIS04,DIS01"),
                    ConstructionCatalogBaseline.HEAVY),
            new Draft(Set.of("CON18", "CON19", "CON20"), List.of("DIS04,DIS01,ORB", "DIS04,ORB"),
                    ConstructionCatalogBaseline.HEAVY));

    private ConstructionTerrainRedesign() {
    }

    static void ensure(ConstructionTypeRepository types, ConstructionModifierRepository modifiers) {
        if (types.findAll().stream().noneMatch(ConstructionTerrainRedesign::old)) {
            return;
        }
        settle(types, modifiers);
        farm(types, modifiers);
        water(types);
        geothermal(types);
        hydroponics(types);
        asteroids(types, modifiers);
        for (ConstructionType t : types.findAll()) {
            if (old(t)) {
                t.setDistricts(districts(t));
                types.save(t);
            }
        }
    }

    private static boolean old(ConstructionType t) {
        return t.districtCodes().stream().anyMatch(d -> d.startsWith(OLD_PREFIX));
    }

    /** Viviendas y hábitats: donde deja la urbanizabilidad, y siempre al 100 %. */
    private static void settle(ConstructionTypeRepository types, ConstructionModifierRepository modifiers) {
        for (ConstructionType t : types.findAll()) {
            if (t.getKind() == ConstructionKind.HABITAT && OLD_HABITAT_ZONES.equals(t.getRequiredZones())) {
                t.setRequiredZones("");
                types.save(t);
            }
            if (t.getKind() == ConstructionKind.HOUSING) {
                OLD_HOUSING_MODIFIERS.forEach((zone, percent) ->
                        remove(modifiers, t.getCode(), zone, ModifierEffect.HOUSING, percent));
            }
        }
    }

    /** La granja deja de necesitar yacimiento: trabaja al aire libre en clima templado o árido. */
    private static void farm(ConstructionTypeRepository types, ConstructionModifierRepository modifiers) {
        ConstructionVariantsBaseline.draft(types, ConstructionCatalogBaseline.FARM_CODE,
                ConstructionCatalogBaseline.FARM_BUILDING).filter(ConstructionType::isExtraction).ifPresent(t -> {
                    String notes = t.getNotes();
                    int jobs = t.getJobs();
                    ConstructionCatalogBaseline.farm(t);
                    t.setJobs(jobs);
                    if (!notes.isEmpty()) {
                        t.setNotes(notes);
                    }
                    if (OLD_FARM_NAME.equals(t.getName())) {
                        t.setName(ConstructionCatalogBaseline.FARM_NAME);
                    }
                    types.save(t);
                    remove(modifiers, t.getCode(), ConstructionVariantsBaseline.FROZEN, ModifierEffect.PRODUCTION,
                            OLD_FROZEN_FARMING);
                    ConstructionVariantsBaseline.modifier(modifiers, t.getCode(),
                            ConstructionVariantsBaseline.FERTILE_SOIL, ModifierEffect.PRODUCTION,
                            PlaceBonuses.OLD_FERTILE_FARMING);
                });
    }

    /** Sin atmósfera, el agua es hielo: planta de deshielo y no pozo. */
    private static void water(ConstructionTypeRepository types) {
        String ice = ConstructionVariantsBaseline.FROZEN;
        for (ConstructionType t : types.findAll()) {
            if (!ConstructionVariantsBaseline.WATER_BUILDING.equals(t.getProductionBuilding())) {
                continue;
            }
            if (ice.equals(t.getExcludedZones())) {
                ConstructionVariantsBaseline.exclude(t, ConstructionVariantsBaseline.AIRLESS);
                types.save(t);
            } else if (ice.equals(t.getRequiredZones())) {
                t.setRequiredZones(ice + "," + ConstructionVariantsBaseline.AIRLESS);
                types.save(t);
            }
        }
    }

    private static void geothermal(ConstructionTypeRepository types) {
        types.findAll().stream().filter(t -> ConstructionVariantsBaseline.GEOTHERMAL.equals(t.getRequiredZones()))
                .forEach(t -> {
                    t.setRequiredZones(ConstructionVariantsBaseline.GEOTHERMAL + ","
                            + ConstructionVariantsBaseline.VOLCANIC_FIELD);
                    types.save(t);
                });
    }

    /** La granja hidropónica, antes solo orbital, también en cualquier distrito natural. */
    private static void hydroponics(ConstructionTypeRepository types) {
        types.findAll().stream().filter(t -> ConstructionCatalogBaseline.HYDROPONIC_BUILDING
                .equals(t.getProductionBuilding()) && ConstructionType.ORBITAL.equals(t.getDistricts())).forEach(t -> {
                    t.setDistricts(ConstructionCatalogBaseline.ANY_ORBITAL);
                    if (OLD_HYDROPONICS_NOTES.equals(t.getNotes())) {
                        t.setNotes(ConstructionCatalogBaseline.HYDROPONICS_NOTES);
                    }
                    types.save(t);
                });
    }

    /** Lo que nombraba la microgravedad pasa a nombrar los asteroides. */
    private static void asteroids(ConstructionTypeRepository types, ConstructionModifierRepository modifiers) {
        for (ConstructionType t : types.findAll()) {
            if (t.requiredZoneCodes().contains(OLD_MICROGRAVITY) || t.excludedZoneCodes().contains(OLD_MICROGRAVITY)) {
                t.setRequiredZones(asteroids(t.requiredZoneCodes()));
                t.setExcludedZones(asteroids(t.excludedZoneCodes()));
                types.save(t);
            }
        }
        for (ConstructionModifier m : List.copyOf(modifiers.findAll())) {
            if (m.getZoneCode().equals(OLD_MICROGRAVITY)) {
                ConstructionVariantsBaseline.modifier(modifiers, m.getConstructionCode(),
                        ConstructionVariantsBaseline.ASTEROIDS, m.getEffect(), m.getPercent());
                modifiers.delete(m);
            }
        }
    }

    private static String asteroids(List<String> codes) {
        return codes.stream().map(z -> z.equals(OLD_MICROGRAVITY) ? ConstructionVariantsBaseline.ASTEROIDS : z)
                .distinct().collect(Collectors.joining(","));
    }

    /** Los terrenos nuevos de una construcción que aún nombra tipos de distrito antiguos. */
    private static String districts(ConstructionType t) {
        Set<String> now = Set.copyOf(t.districtCodes());
        for (Draft d : DRAFTS) {
            if (d.codes().contains(t.getCode()) && d.before().stream().anyMatch(b -> codes(b).equals(now))) {
                return d.after();
            }
        }
        Set<String> out = new LinkedHashSet<>();
        t.districtCodes().forEach(c -> out.add(c.startsWith(OLD_PREFIX) ? ConstructionType.ANY_DISTRICT : c));
        return String.join(",", out);
    }

    private static Set<String> codes(String csv) {
        return Arrays.stream(csv.split(",")).collect(Collectors.toSet());
    }

    /** Borra un modificador solo si sigue con el valor del borrador anterior. */
    static void remove(ConstructionModifierRepository modifiers, String code, String zone,
                               ModifierEffect effect, int percent) {
        modifiers.findByConstructionCode(code).stream().filter(m -> m.getZoneCode().equals(zone)
                && m.getEffect() == effect && m.getPercent() == percent).toList().forEach(modifiers::delete);
    }
}
