package com.microgames.fallenempire.colony.catalog.seed;

import java.util.List;
import java.util.Optional;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionModifier;
import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;

/**
 * Borrador de las variantes por clima y características (docs/diseno-distritos.md 5), que el personal ajusta en la
 * herramienta: cinco construcciones nuevas (planta de deshielo, desalinizadora, planta geotérmica, cosechadora
 * atmosférica y satélites solares), dónde no van algunas de las de siempre y las
 * bonificaciones ({@link PlaceBonuses}). Se aplica una sola
 * vez, cuando el catálogo aún no tiene planta geotérmica; los cambios a construcciones existentes solo tocan las del
 * borrador (mismo código y mismo edificio de producción).
 */
public final class ConstructionVariantsBaseline {

    /** Climas, características y terrenos del catálogo de lugares. */
    static final String ARID = "ZON02";
    static final String FROZEN = "ZON03";
    static final String COAST = "ZON04";
    static final String GEOTHERMAL = "ZON05";
    static final String EXPOSED = "ZON06";
    static final String IRRADIATED = "ZON07";
    static final String UNSTABLE = "ZON08";
    static final String DENSE_ATMOSPHERE = "ZON09";
    static final String FERTILE_SOIL = "ZON12";
    static final String AIRLESS = "ZON14";
    static final String GLACIAL = "ZON16";
    static final String VOLCANIC_FIELD = "TER05";
    static final String GEYSERS = "TER13";
    /** Dónde va la geotérmica: con actividad geotérmica, en un campo volcánico o entre géiseres. */
    static final String GEOTHERMAL_PLACES = String.join(",", GEOTHERMAL, VOLCANIC_FIELD, GEYSERS);
    static final String ASTEROIDS = "TER06";

    /** Edificios de producción del catálogo de economía. */
    static final String WATER_BUILDING = "BLD001";
    static final String POWER_BUILDING = "BLD002";
    static final String MINE_BUILDING = "BLD003";
    static final String QUARRY_BUILDING = "BLD004";
    static final String GAS_BUILDING = "BLD005";

    static final String DEICER_CODE = "CON30";
    static final String DESALINATION_CODE = "CON31";
    static final String GEOTHERMAL_CODE = "CON32";
    static final String HARVESTER_CODE = "CON33";

    /** La desalinizadora: agua del mar, sin yacimiento y con más energía que el pozo. */
    static final String WATER = "RES000";
    static final int DESALINATION_ENERGY = -3;
    static final String DEICER_NOTES = "Saca el agua de los yacimientos helados: gasta más energía que el pozo.";
    static final String DESALINATION_NOTES = "Agua del mar: en distritos con costa, sin yacimiento. Gasta más energía que "
            + "el pozo.";
    static final String GEOTHERMAL_NOTES = "Energía del calor del planeta: más que la planta solar y sin depender de la "
            + "estrella.";
    /** La geotérmica: la planta solar (12) + 50 %, sin depender de la estrella. */
    static final int GEOTHERMAL_ENERGY = 18;

    /** Industria pesada del borrador (no va en terreno inestable) y su edificio de producción. */
    static final String[][] HEAVY_INDUSTRY = {
            {"CON11", "BLD007"}, {"CON12", "BLD008"}, {"CON13", "BLD009"}, {"CON14", "BLD010"},
            {"CON16", "BLD012"}, {"CON18", "BLD014"}, {"CON19", "BLD015"}, {"CON20", "BLD016"}};

    static final String OLD_WELL_NAME = "Pozo / planta de tratamiento";

    private ConstructionVariantsBaseline() {
    }

    public static void seed(ConstructionTypeRepository types, ConstructionModifierRepository modifiers) {
        boolean applied = types.findAll().stream().anyMatch(t -> POWER_BUILDING.equals(t.getProductionBuilding())
                && t.requiredZoneCodes().contains(GEOTHERMAL));
        if (applied) {
            return;
        }
        newProduction(types, DEICER_CODE, "Planta de deshielo", WATER_BUILDING, true,
                ConstructionCatalogBaseline.ANY, String.join(",", FROZEN, AIRLESS, GLACIAL), ConstructionCatalogBaseline.SHORT, 1800, -3,
                DEICER_NOTES);
        String desalination = newProduction(types, DESALINATION_CODE, "Desalinizadora", WATER_BUILDING, true,
                ConstructionCatalogBaseline.ANY, COAST, ConstructionCatalogBaseline.SHORT, 1600,
                DESALINATION_ENERGY, DESALINATION_NOTES);
        types.findByCode(desalination).ifPresent(t -> {
            t.setAmbientResource(WATER);
            types.save(t);
        });
        String geothermal = newProduction(types, GEOTHERMAL_CODE, "Planta geotérmica", POWER_BUILDING, false,
                ConstructionCatalogBaseline.ANY, GEOTHERMAL_PLACES, ConstructionCatalogBaseline.MEDIUM, 3000,
                GEOTHERMAL_ENERGY, GEOTHERMAL_NOTES);
        types.findByCode(geothermal).ifPresent(t -> {
            t.setSolar(false);
            types.save(t);
        });
        newProduction(types, HARVESTER_CODE, "Cosechadora atmosférica", GAS_BUILDING, true,
                ConstructionCatalogBaseline.ANY, DENSE_ATMOSPHERE, ConstructionCatalogBaseline.MEDIUM, 2500, -3,
                GasGiantPlacement.HARVESTER_NOTES);
        GasGiantPlacement.addSatellites(types);
        GasGiantPlacement.noStorageInClouds(types);

        draft(types, "CON05", WATER_BUILDING).ifPresent(t -> {
            exclude(t, FROZEN);
            exclude(t, AIRLESS);
            exclude(t, GLACIAL);
            if (OLD_WELL_NAME.equals(t.getName())) {
                t.setName("Pozo");
            }
            types.save(t);
        });
        draft(types, "CON10", "BLD006").ifPresent(t -> {
            exclude(t, IRRADIATED);
            types.save(t);
        });
        draft(types, "CON06", POWER_BUILDING).ifPresent(t -> {
            exclude(t, DENSE_ATMOSPHERE);
            types.save(t);
        });
        draft(types, "CON09", GAS_BUILDING).ifPresent(t -> {
            exclude(t, DENSE_ATMOSPHERE);
            types.save(t);
        });
        for (String[] heavy : HEAVY_INDUSTRY) {
            draft(types, heavy[0], heavy[1]).ifPresent(t -> {
                exclude(t, UNSTABLE);
                types.save(t);
            });
        }
        IndustryPlacement.noLightInClouds(types);
        PlaceBonuses.seed(types, modifiers);
        types.findAll().stream().filter(t -> t.getKind() == ConstructionKind.LOCAL_GOVERNMENT).forEach(t -> {
            t.setSolar(false);
            types.save(t);
        });
    }

    /** Una construcción de producción nueva con lo que pide su distrito; devuelve el código que le tocó. */
    static String newProduction(ConstructionTypeRepository types, String wanted, String name, String building,
                                boolean extraction, String districts, String zone, int seconds, int credits,
                                int energy, String notes) {
        String code = ConstructionCatalogBaseline.free(types, wanted);
        ConstructionCatalogBaseline.production(types, code, name, building, extraction, districts, seconds, credits,
                energy);
        types.findByCode(code).ifPresent(t -> {
            t.setRequiredZones(zone);
            t.setNotes(notes);
            types.save(t);
        });
        return code;
    }

    /** La construcción del borrador con ese código, si sigue siendo de ese edificio de producción. */
    static Optional<ConstructionType> draft(ConstructionTypeRepository types, String code, String building) {
        return types.findByCode(code).filter(t -> building.equals(t.getProductionBuilding()));
    }

    static void exclude(ConstructionType t, String zone) {
        if (!t.excludedZoneCodes().contains(zone)) {
            t.setExcludedZones(t.getExcludedZones().isEmpty() ? zone : t.getExcludedZones() + "," + zone);
        }
    }

    static void modifier(ConstructionModifierRepository modifiers, String code, String zone,
                                 ModifierEffect effect, int percent) {
        boolean exists = modifiers.findByConstructionCode(code).stream()
                .anyMatch(m -> m.getZoneCode().equals(zone) && m.getEffect() == effect);
        if (!exists) {
            modifiers.save(new ConstructionModifier(code, zone, effect, percent));
        }
    }
}
