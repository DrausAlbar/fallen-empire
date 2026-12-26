package com.microgames.fallenempire.colony.catalog;

import java.util.Optional;
import java.util.Set;

/**
 * Especialización de un distrito (26-12-2026, decisión del usuario; docs/diseno-distritos.md 5.5), que se elige en su
 * gobierno de distrito: qué edificios mejora y en qué. Cada edificio es de una sola especialización o de ninguna. El
 * nombre se guarda en la base de datos (10 letras como mucho).
 */
public enum DistrictSpecialization {
    FARMING("Agrícola", ModifierEffect.PRODUCTION, "granjas, hidropónicas y plantas alimentarias"),
    EXTRACTION("Extractiva", ModifierEffect.PRODUCTION, "extractores, desalinizadoras y plantas atmosféricas"),
    ENERGY("Energética", ModifierEffect.ENERGY, "plantas solares y geotérmicas"),
    INDUSTRY("Industrial", ModifierEffect.PRODUCTION, "refinerías y fábricas"),
    HOUSING("Residencial", ModifierEffect.HOUSING, "viviendas y hábitats");

    /** Granja, granja hidropónica y planta alimentaria. */
    private static final Set<String> FARMING_BUILDINGS = Set.of("BLD006", "BLD018", "BLD011");
    /** La planta atmosférica: saca gases del aire con recetas, no de un yacimiento. */
    private static final String ATMOSPHERIC_BUILDING = "BLD019";

    private final String label;
    private final ModifierEffect effect;
    private final String buildings;

    DistrictSpecialization(String label, ModifierEffect effect, String buildings) {
        this.label = label;
        this.effect = effect;
        this.buildings = buildings;
    }

    public String getLabel() {
        return label;
    }

    /** Lo que mejora de sus edificios. */
    public ModifierEffect getEffect() {
        return effect;
    }

    /** Los edificios que mejora, para enseñarlos. */
    public String getBuildings() {
        return buildings;
    }

    /** La especialización que mejora ese edificio, si alguna lo hace. */
    public static Optional<DistrictSpecialization> of(ConstructionType t) {
        return switch (t.getKind()) {
            case HOUSING, HABITAT -> Optional.of(HOUSING);
            case PRODUCTION -> Optional.of(production(t));
            default -> Optional.empty();
        };
    }

    private static DistrictSpecialization production(ConstructionType t) {
        if (t.isExtraction() || ATMOSPHERIC_BUILDING.equals(t.getProductionBuilding())) {
            return EXTRACTION;
        }
        if (t.getEnergy() > 0) {
            return ENERGY;
        }
        return FARMING_BUILDINGS.contains(t.getProductionBuilding()) ? FARMING : INDUSTRY;
    }

    /** La de ese nombre guardado; vacía si no hay ninguna elegida. */
    public static Optional<DistrictSpecialization> parse(String name) {
        for (DistrictSpecialization s : values()) {
            if (s.name().equals(name)) {
                return Optional.of(s);
            }
        }
        return Optional.empty();
    }
}
