package com.microgames.fallenempire.colony.catalog.seed;

import java.util.List;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;

/**
 * Los edificios de las capas de nubes de un gigante gaseoso, decididos el 25-12-2026 (docs/diseno-distritos.md 5.1): la
 * cosechadora saca solo el gas de su yacimiento, la energía es de los satélites solares y los almacenes van en el
 * orbital, nada flotante. {@link #ensure} pasa un catálogo ya cargado, una sola vez: mientras la cosechadora siga dando
 * el helio del borrador anterior.
 */
final class GasGiantPlacement {

    static final String SATELLITES_CODE = "CON48";
    static final String SATELLITES_NAME = "Satélites solares";
    /** Menos eficientes y más costosos que la planta solar (12 de energía y 1.500 créditos). */
    static final int SATELLITES_ENERGY = 8;
    static final int SATELLITES_COST = 2250;
    static final String SATELLITES_NOTES = "La planta solar de las capas de nubes: da menos energía y cuesta más. "
            + "También depende de la estrella.";
    static final String HARVESTER_NOTES = "Gasífera de las atmósferas densas: saca el gas de su yacimiento.";

    private static final String OLD_HARVESTER_NOTES =
            "Gasífera de las atmósferas densas: además del gas de su yacimiento saca algo de helio.";
    private static final String OLD_HARVESTER_COPRODUCT = "RES010";
    private static final double OLD_HARVESTER_RATIO = 0.2;

    private GasGiantPlacement() {
    }

    static void ensure(ConstructionTypeRepository types) {
        List<ConstructionType> harvesters = types.findAll().stream().filter(GasGiantPlacement::oldHarvester).toList();
        if (harvesters.isEmpty()) {
            return;
        }
        if (types.findAll().stream().noneMatch(GasGiantPlacement::satellites)) {
            addSatellites(types);
        }
        noStorageInClouds(types);
        harvesters.forEach(t -> onlyItsDeposit(t, types));
    }

    /** Los satélites solares: en los distritos de atmósfera densa, donde no va la planta solar. */
    static void addSatellites(ConstructionTypeRepository types) {
        ConstructionVariantsBaseline.newProduction(types, SATELLITES_CODE, SATELLITES_NAME,
                ConstructionVariantsBaseline.POWER_BUILDING, false, ConstructionCatalogBaseline.ANY,
                ConstructionVariantsBaseline.DENSE_ATMOSPHERE, ConstructionCatalogBaseline.SHORT, SATELLITES_COST,
                SATELLITES_ENERGY, SATELLITES_NOTES);
    }

    /** Ningún almacén ni depósito en las nubes: en un gigante gaseoso van en el orbital (o en los anillos). */
    static void noStorageInClouds(ConstructionTypeRepository types) {
        types.findAll().stream().filter(t -> t.getKind() == ConstructionKind.STORAGE).forEach(t -> {
            ConstructionVariantsBaseline.exclude(t, ConstructionVariantsBaseline.DENSE_ATMOSPHERE);
            types.save(t);
        });
    }

    /** Quita el helio. Se hace lo último: marca que el paso ya está hecho. */
    private static void onlyItsDeposit(ConstructionType t, ConstructionTypeRepository types) {
        if (OLD_HARVESTER_NOTES.equals(t.getNotes())) {
            t.setNotes(HARVESTER_NOTES);
        }
        t.setExtractionCoproduct("");
        t.setExtractionCoproductRatio(0);
        types.save(t);
    }

    private static boolean oldHarvester(ConstructionType t) {
        return t.isExtraction() && ConstructionVariantsBaseline.GAS_BUILDING.equals(t.getProductionBuilding())
                && inClouds(t) && OLD_HARVESTER_COPRODUCT.equals(t.getExtractionCoproduct())
                && t.getExtractionCoproductRatio() == OLD_HARVESTER_RATIO;
    }

    private static boolean satellites(ConstructionType t) {
        return ConstructionVariantsBaseline.POWER_BUILDING.equals(t.getProductionBuilding()) && t.isSolar()
                && inClouds(t);
    }

    private static boolean inClouds(ConstructionType t) {
        return t.requiredZoneCodes().contains(ConstructionVariantsBaseline.DENSE_ATMOSPHERE);
    }
}
