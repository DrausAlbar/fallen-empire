package com.microgames.fallenempire.map.catalog.seed;

import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;

/**
 * En clima abrasador no hay yacimientos de agua (25-12-2026, decisión del usuario). Pasa un catálogo ya cargado mientras el
 * clima tenga sus notas del borrador anterior.
 */
final class ScorchingWithoutWater {

    static final String CLIMATE = "ZON13";
    static final String WATER_FAMILY = "FAM04";
    static final String NOTES = "Solo hábitats; sin yacimientos de agua.";
    private static final String OLD_NOTES = "Solo hábitats.";

    private ScorchingWithoutWater() {
    }

    static void ensure(PlaceCatalogLoader.Repos r) {
        r.zones().findByCode(CLIMATE).filter(z -> OLD_NOTES.equals(z.getNotes())).ifPresent(z -> {
            z.setNotes(NOTES);
            if (z.getBlockedFamily().isEmpty()) {
                z.setBlockedFamily(WATER_FAMILY);
            }
            r.zones().save(z);
        });
    }
}
