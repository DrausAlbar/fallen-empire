package com.microgames.fallenempire.colony;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.rules.DistrictBonus;

/** Lo que da el gobierno de distrito de cada distrito de una colonia ({@link DistrictBonus}), por posición. */
public record DistrictBonuses(Map<Integer, DistrictBonus> byPosition) {

    public static DistrictBonuses of(List<ColonyBuilding> built, Map<String, ConstructionType> types) {
        Map<Integer, DistrictBonus> out = new HashMap<>();
        for (ColonyBuilding b : built) {
            ConstructionType t = types.get(b.getTypeCode());
            if (t != null && (t.getKind() == ConstructionKind.DISTRICT_OFFICE || t.getDistrictProductionPercent() > 0)) {
                out.put(b.getPosition(), DistrictBonus.of(t, b.getLevel(), b.getSpecialization()));
            }
        }
        return new DistrictBonuses(out);
    }

    /** Lo de ese distrito; nada si no tiene gobierno de distrito. */
    public DistrictBonus at(int position) {
        return byPosition.getOrDefault(position, DistrictBonus.NONE);
    }
}
