package com.microgames.fallenempire.colony.catalog.seed;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.rules.DistrictBonus;

/**
 * El gobierno de distrito tenía un solo nivel y pasa a tener los que hacen falta para elegir la especialización de su distrito
 * (26-12-2026, {@link DistrictBonus#MIN_LEVEL}). Pasa un catálogo ya cargado una sola vez: mientras siga con las notas del
 * borrador anterior ({@link OfficeBatteryPlacement}).
 */
final class DistrictOfficeLevels {

    static final int MAX_LEVEL = DistrictBonus.MIN_LEVEL;
    static final String NOTES = "Uno por distrito, menos en el orbital y en las capas de nubes: los edificios de su "
            + "distrito producen más. A nivel 3 se elige la especialización del distrito.";
    private static final int OLD_MAX_LEVEL = 1;

    private DistrictOfficeLevels() {
    }

    static void ensure(ConstructionTypeRepository types) {
        for (ConstructionType t : types.findAll()) {
            if (t.getKind() == ConstructionKind.DISTRICT_OFFICE
                    && OfficeBatteryPlacement.OFFICE_NOTES.equals(t.getNotes())) {
                t.setNotes(NOTES);
                if (t.getMaxLevel() == OLD_MAX_LEVEL) {
                    t.setMaxLevel(MAX_LEVEL);
                }
                types.save(t);
            }
        }
    }
}
