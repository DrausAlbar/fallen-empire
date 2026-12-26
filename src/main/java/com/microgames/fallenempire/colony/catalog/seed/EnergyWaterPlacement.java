package com.microgames.fallenempire.colony.catalog.seed;

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;

/**
 * Pasa un catálogo de construcciones ya cargado a dónde van los productores de energía y de agua desde el 25-12-2026
 * (docs/diseno-distritos.md 5.1): la planta eléctrica es la planta solar, también en el orbital y no en atmósfera densa;
 * la geotérmica, también entre géiseres; la desalinizadora saca el agua del mar, sin yacimiento; y se quitan sus
 * bonificaciones de antes (las de ahora las pone {@link PlaceBonuses}). Cada paso, una sola vez: mientras el edificio siga como en el borrador
 * anterior.
 */
final class EnergyWaterPlacement {

    private static final String OLD_SOLAR_NAME = "Planta eléctrica";
    private static final Map<String, Integer> OLD_SOLAR_BONUSES = Map.of(ConstructionVariantsBaseline.EXPOSED, 50,
            ConstructionVariantsBaseline.ARID, 20);
    private static final String OLD_GEOTHERMAL_PLACES = ConstructionVariantsBaseline.GEOTHERMAL + ","
            + ConstructionVariantsBaseline.VOLCANIC_FIELD;
    private static final int OLD_DESALINATION_ENERGY = -2;
    private static final int OLD_DESALINATION_BONUS = 20;
    private static final int OLD_DEICER_BONUS = 50;
    private static final List<String> ICE = List.of(ConstructionVariantsBaseline.FROZEN,
            ConstructionVariantsBaseline.AIRLESS, ConstructionVariantsBaseline.GLACIAL);
    /** Notas del borrador anterior y las de ahora. */
    private static final Map<String, String> NOTES = Map.of(
            "Energía del calor del planeta: más que la planta eléctrica y sin depender de la estrella.",
            ConstructionVariantsBaseline.GEOTHERMAL_NOTES,
            "Saca el agua de los yacimientos helados, con más rendimiento y más energía que el pozo.",
            ConstructionVariantsBaseline.DEICER_NOTES,
            "Saca el agua del mar en la costa, con algo más de rendimiento y de energía que el pozo.",
            ConstructionVariantsBaseline.DESALINATION_NOTES);

    private EnergyWaterPlacement() {
    }

    static void ensure(ConstructionTypeRepository types, ConstructionModifierRepository modifiers) {
        types.findAll().stream().filter(EnergyWaterPlacement::oldSolar).forEach(t -> solar(t, types, modifiers));
        types.findAll().stream().filter(EnergyWaterPlacement::oldGeothermal).forEach(t -> {
            t.setRequiredZones(ConstructionVariantsBaseline.GEOTHERMAL_PLACES);
            notes(t);
            types.save(t);
        });
        List<ConstructionType> desalination = types.findAll().stream().filter(EnergyWaterPlacement::oldDesalination)
                .toList();
        if (!desalination.isEmpty()) {
            types.findAll().stream().filter(EnergyWaterPlacement::deicer).forEach(t -> deicer(t, types, modifiers));
            desalination.forEach(t -> desalination(t, types, modifiers));
        }
    }

    // ---------- Energía ----------

    /** La de antes, solo en distritos naturales; los satélites solares también, pero piden atmósfera densa. */
    private static boolean oldSolar(ConstructionType t) {
        return power(t) && t.isSolar() && t.getRequiredZones().isEmpty() && t.getDistricts().equals(ConstructionCatalogBaseline.ANY);
    }

    private static void solar(ConstructionType t, ConstructionTypeRepository types,
                              ConstructionModifierRepository modifiers) {
        if (hasOldBonuses(t, modifiers)) {
            OLD_SOLAR_BONUSES.forEach((zone, percent) -> ConstructionTerrainRedesign.remove(modifiers, t.getCode(), zone,
                    ModifierEffect.ENERGY, percent));
        }
        if (OLD_SOLAR_NAME.equals(t.getName())) {
            t.setName(ConstructionCatalogBaseline.SOLAR_NAME);
        }
        ConstructionVariantsBaseline.exclude(t, ConstructionVariantsBaseline.DENSE_ATMOSPHERE);
        t.setDistricts(ConstructionCatalogBaseline.ANY_ORBITAL);
        types.save(t);
    }

    /** Las de antes se reconocen por la de alta insolación: la de árido vale lo mismo que ahora. */
    private static boolean hasOldBonuses(ConstructionType t, ConstructionModifierRepository modifiers) {
        String exposed = ConstructionVariantsBaseline.EXPOSED;
        return modifiers.findByConstructionCode(t.getCode()).stream().anyMatch(m -> m.getZoneCode().equals(exposed)
                && m.getEffect() == ModifierEffect.ENERGY && m.getPercent() == OLD_SOLAR_BONUSES.get(exposed));
    }

    private static boolean oldGeothermal(ConstructionType t) {
        return power(t) && t.getRequiredZones().equals(OLD_GEOTHERMAL_PLACES);
    }

    private static boolean power(ConstructionType t) {
        return ConstructionVariantsBaseline.POWER_BUILDING.equals(t.getProductionBuilding());
    }

    // ---------- Agua ----------

    /** La que aún pide un yacimiento en la costa. Se cambia la última: su cambio marca que el agua ya está hecha. */
    private static boolean oldDesalination(ConstructionType t) {
        return waterExtractor(t) && t.getRequiredZones().equals(ConstructionVariantsBaseline.COAST) && !t.drawsAmbient();
    }

    private static void desalination(ConstructionType t, ConstructionTypeRepository types,
                                     ConstructionModifierRepository modifiers) {
        ConstructionTerrainRedesign.remove(modifiers, t.getCode(), ConstructionVariantsBaseline.COAST,
                ModifierEffect.PRODUCTION, OLD_DESALINATION_BONUS);
        if (t.getEnergy() == OLD_DESALINATION_ENERGY) {
            t.setEnergy(ConstructionVariantsBaseline.DESALINATION_ENERGY);
        }
        notes(t);
        t.setAmbientResource(ConstructionVariantsBaseline.WATER);
        types.save(t);
    }

    private static boolean deicer(ConstructionType t) {
        return waterExtractor(t) && !t.requiredZoneCodes().isEmpty()
                && Set.copyOf(ICE).containsAll(t.requiredZoneCodes());
    }

    private static void deicer(ConstructionType t, ConstructionTypeRepository types,
                               ConstructionModifierRepository modifiers) {
        ICE.forEach(zone -> ConstructionTerrainRedesign.remove(modifiers, t.getCode(), zone, ModifierEffect.PRODUCTION,
                OLD_DEICER_BONUS));
        notes(t);
        types.save(t);
    }

    private static boolean waterExtractor(ConstructionType t) {
        return t.isExtraction() && ConstructionVariantsBaseline.WATER_BUILDING.equals(t.getProductionBuilding());
    }

    private static void notes(ConstructionType t) {
        t.setNotes(NOTES.getOrDefault(t.getNotes(), t.getNotes()));
    }
}
