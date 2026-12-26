package com.microgames.fallenempire.colony.catalog.seed;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;

/**
 * El gobierno de distrito y la batería planetaria no van en las capas de nubes (25-12-2026, decisión del usuario;
 * docs/diseno-distritos.md 5.1): en ellas solo quedan la cosechadora y los satélites solares. Pasa un catálogo ya cargado
 * una sola vez: mientras cada uno siga con las notas del borrador anterior.
 */
final class OfficeBatteryPlacement {

    static final String OFFICE_NOTES = "Uno por distrito, menos en el orbital y en las capas de nubes: los edificios de su "
            + "distrito producen más.";
    static final String BATTERY_NOTES = "Defensa en superficie: en cualquier distrito natural menos en las capas de nubes.";
    private static final String OLD_OFFICE_NOTES = "Uno por distrito, menos en el orbital: los edificios de su distrito "
            + "producen más.";
    private static final String OLD_BATTERY_NOTES = "";

    private OfficeBatteryPlacement() {
    }

    static void ensure(ConstructionTypeRepository types) {
        for (ConstructionType t : types.findAll()) {
            if (t.getKind() == ConstructionKind.DISTRICT_OFFICE && OLD_OFFICE_NOTES.equals(t.getNotes())) {
                outOfClouds(t, OFFICE_NOTES);
                types.save(t);
            } else if (oldBattery(t)) {
                outOfClouds(t, BATTERY_NOTES);
                types.save(t);
            }
        }
    }

    static void outOfClouds(ConstructionType t, String notes) {
        ConstructionVariantsBaseline.exclude(t, ConstructionVariantsBaseline.DENSE_ATMOSPHERE);
        t.setNotes(notes);
    }

    private static boolean oldBattery(ConstructionType t) {
        return t.getKind() == ConstructionKind.DEFENSE
                && ConstructionCatalogBaseline.BATTERY_CLASS.equals(t.getDefenseClass())
                && t.getDistricts().equals(ConstructionCatalogBaseline.ANY) && OLD_BATTERY_NOTES.equals(t.getNotes());
    }
}
