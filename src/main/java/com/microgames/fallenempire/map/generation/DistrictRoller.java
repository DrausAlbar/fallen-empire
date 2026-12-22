package com.microgames.fallenempire.map.generation;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.WeightTable;

/**
 * Tipos de un distrito natural: cada tipo sale con su % del tipo de planeta, por orden de código; uno que choca con otro
 * que ya salió antes (exclusiones) se descarta, y si no queda ninguno el distrito es del tipo de reserva. Es la misma
 * regla que cuenta {@code PlaceOdds.districtKinds}.
 */
final class DistrictRoller {

    private DistrictRoller() {
    }

    static List<String> roll(PlaceCatalog c, String planetType, Random rng) {
        List<DistrictKind> rolled = new ArrayList<>();
        List<String> kinds = new ArrayList<>();
        for (DistrictKind k : c.districts()) {
            if (!Picks.chance(c.weight(WeightTable.PLANET_DISTRICTS, planetType, k.getCode()), rng)) {
                continue;
            }
            boolean excluded = rolled.stream().anyMatch(r -> excludes(r, k));
            rolled.add(k);
            if (!excluded) {
                kinds.add(k.getCode());
            }
        }
        if (kinds.isEmpty()) {
            c.districts().stream().filter(DistrictKind::isFallback).findFirst().ifPresent(f -> kinds.add(f.getCode()));
        }
        return kinds;
    }

    static boolean excludes(DistrictKind a, DistrictKind b) {
        return a.excludedCodes().contains(b.getCode()) || b.excludedCodes().contains(a.getCode());
    }
}
