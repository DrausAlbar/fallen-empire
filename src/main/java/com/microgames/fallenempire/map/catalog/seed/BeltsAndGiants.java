package com.microgames.fallenempire.map.catalog.seed;

import java.util.List;
import java.util.Optional;

import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.PlaceWeight;
import com.microgames.fallenempire.map.catalog.WeightTable;

/**
 * Los asteroides no tienen gases (su parte pasa al hielo) y los gigantes gaseosos no tienen oxígeno (25-12-2026, decisión del
 * usuario). Pasa un catálogo ya cargado una sola vez: mientras los asteroides sigan con los porcentajes del borrador anterior.
 * Uno anterior a {@link PlaceClimateRedesign} carga los asteroides ya sin gases, y el oxígeno se lo quita ese paso.
 */
final class BeltsAndGiants {

    private static final String ASTEROIDS = "TER06";
    private static final String GASES = "FAM03";
    private static final String WATER = "FAM04";
    private static final double OLD_GASES = 5;
    private static final double OLD_WATER = 15;

    private static final String GAS_GIANT = "PLA07";
    private static final String OXYGEN = "RES011";
    private static final double OLD_OXYGEN = 5;

    private BeltsAndGiants() {
    }

    static void ensure(PlaceCatalogLoader.Repos r) {
        List<PlaceWeight> weights = r.weights().findAll();
        Optional<PlaceWeight> gases = cell(weights, WeightTable.TERRAIN_FAMILIES, ASTEROIDS, GASES, OLD_GASES);
        Optional<PlaceWeight> water = cell(weights, WeightTable.TERRAIN_FAMILIES, ASTEROIDS, WATER, OLD_WATER);
        if (gases.isEmpty() || water.isEmpty()) {
            return;
        }
        noOxygen(r, weights);
        water.get().setValue(OLD_WATER + OLD_GASES);
        r.weights().save(water.get());
        r.weights().delete(gases.get());
    }

    /** Quita el oxígeno de los gigantes gaseosos, si sigue como en el borrador anterior. */
    static void noOxygen(PlaceCatalogLoader.Repos r, List<PlaceWeight> weights) {
        cell(weights, WeightTable.PLANET_RESOURCES, GAS_GIANT, OXYGEN, OLD_OXYGEN).ifPresent(r.weights()::delete);
    }

    /** La celda, si sigue con ese valor. */
    private static Optional<PlaceWeight> cell(List<PlaceWeight> weights, WeightTable table, String row, String column,
                                              double value) {
        return weights.stream().filter(w -> w.getTable() == table && w.getRowCode().equals(row)
                && w.getColumnCode().equals(column) && w.getValue() == value).findFirst();
    }
}
