package com.microgames.fallenempire.colony.catalog.seed;

import java.util.List;
import java.util.Set;

import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;

/**
 * Pasa un catálogo de construcciones ya cargado a dónde van la mina, la cantera y la gasífera desde el 25-12-2026
 * (docs/diseno-distritos.md 5.1): la gasífera no va en atmósfera densa, que es de la cosechadora, y la mina y la cantera
 * pierden la bonificación de los asteroides. Una sola vez: mientras la gasífera no excluya nada.
 */
final class ExtractorPlacement {

    private static final Set<String> MINING = Set.of(ConstructionVariantsBaseline.MINE_BUILDING,
            ConstructionVariantsBaseline.QUARRY_BUILDING);
    private static final int OLD_ASTEROID_BONUS = 20;

    private ExtractorPlacement() {
    }

    static void ensure(ConstructionTypeRepository types, ConstructionModifierRepository modifiers) {
        List<ConstructionType> gas = types.findAll().stream().filter(ExtractorPlacement::oldGas).toList();
        if (gas.isEmpty()) {
            return;
        }
        types.findAll().stream().filter(t -> t.isExtraction() && MINING.contains(t.getProductionBuilding()))
                .forEach(t -> ConstructionTerrainRedesign.remove(modifiers, t.getCode(),
                        ConstructionVariantsBaseline.ASTEROIDS, ModifierEffect.PRODUCTION, OLD_ASTEROID_BONUS));
        gas.forEach(t -> {
            ConstructionVariantsBaseline.exclude(t, ConstructionVariantsBaseline.DENSE_ATMOSPHERE);
            types.save(t);
        });
    }

    private static boolean oldGas(ConstructionType t) {
        return t.isExtraction() && ConstructionVariantsBaseline.GAS_BUILDING.equals(t.getProductionBuilding())
                && t.getRequiredZones().isEmpty() && t.getExcludedZones().isEmpty();
    }
}
