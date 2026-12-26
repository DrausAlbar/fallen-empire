package com.microgames.fallenempire.colony.catalog.seed;

import java.util.List;
import java.util.Set;

import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;

/**
 * Pasa un catálogo de construcciones ya cargado a dónde se cultiva desde el 25-12-2026 (docs/diseno-distritos.md 5.1): la
 * granja, también en archipiélagos y pantanos; la hidropónica, solo donde no se puede construir la granja y nunca en las
 * capas de nubes. Una sola vez: mientras la hidropónica no tenga ningún límite.
 */
final class CultivationPlacement {

    private static final Set<String> OLD_FARM_TERRAINS = Set.of("TER01", "TER02", "TER04", "TER08");
    private static final String OLD_HYDROPONICS_NOTES = "Vegetal con agua y energía, en cualquier distrito y en el orbital: "
            + "la comida de los planetas no habitables.";

    private CultivationPlacement() {
    }

    static void ensure(ConstructionTypeRepository types) {
        List<ConstructionType> hydroponics = types.findAll().stream().filter(CultivationPlacement::unlimited).toList();
        if (hydroponics.isEmpty()) {
            return;
        }
        types.findAll().stream().filter(CultivationPlacement::oldFarm).forEach(t -> {
            t.setDistricts(ConstructionCatalogBaseline.FARM_TERRAINS);
            types.save(t);
        });
        hydroponics.forEach(t -> {
            onlyWithoutFarm(t);
            if (OLD_HYDROPONICS_NOTES.equals(t.getNotes())) {
                t.setNotes(ConstructionCatalogBaseline.HYDROPONICS_NOTES);
            }
            types.save(t);
        });
    }

    /** Solo donde no cabe la granja normal, y no en las capas de nubes (en un gigante gaseoso, en su orbital). */
    static void onlyWithoutFarm(ConstructionType t) {
        t.setInsteadOf(ConstructionCatalogBaseline.FARM_CODE);
        ConstructionVariantsBaseline.exclude(t, ConstructionVariantsBaseline.DENSE_ATMOSPHERE);
    }

    private static boolean unlimited(ConstructionType t) {
        return ConstructionCatalogBaseline.HYDROPONIC_BUILDING.equals(t.getProductionBuilding())
                && t.getInsteadOf().isEmpty() && t.getExcludedZones().isEmpty();
    }

    private static boolean oldFarm(ConstructionType t) {
        return t.isOpenAir() && ConstructionCatalogBaseline.FARM_BUILDING.equals(t.getProductionBuilding())
                && Set.copyOf(t.districtCodes()).equals(OLD_FARM_TERRAINS);
    }
}
