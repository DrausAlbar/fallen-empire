package com.microgames.fallenempire.colony.catalog;

import java.util.Set;

/**
 * Función de un edificio (decisión del usuario, 25-12-2026): cómo se agrupan al construir en un distrito y en la
 * herramienta, en este orden. La lleva la ficha del edificio ({@link ConstructionType#getCategory}); si no se ha elegido
 * ninguna, es la de {@link #automatic}.
 */
public enum ConstructionCategory {
    ADMINISTRATION("Administración", "fa-landmark"),
    POPULATION("Población", "fa-people-roof"),
    EXTRACTION("Extracción y generación", "fa-mountain"),
    /** Los edificios de las reservas de infraestructura (agua, alimentos, combustibles y energía). */
    LOGISTICS("Logística", "fa-warehouse"),
    REFINING("Refinado", "fa-flask"),
    PRODUCTION("Producción", "fa-industry"),
    MILITARY("Militar", "fa-shield-halved");

    /** Producción primaria sin yacimiento y generación: solar y geotérmica, granja, hidropónica y atmosférica. */
    private static final Set<String> PRIMARY_BUILDINGS = Set.of("BLD002", "BLD006", "BLD018", "BLD019");
    /** Refinerías metalúrgica y tecnológica, planta química y planta de polímeros. */
    private static final Set<String> REFINING_BUILDINGS = Set.of("BLD007", "BLD008", "BLD009", "BLD010");

    private final String label;
    private final String icon;

    ConstructionCategory(String label, String icon) {
        this.label = label;
        this.icon = icon;
    }

    public String getLabel() {
        return label;
    }

    /** Icono (Font Awesome) en la herramienta; el del juego, en colony.view.BuildingIcons. */
    public String getIcon() {
        return icon;
    }

    /** La que le toca a un edificio por su clase y, a los de producción, por su edificio de economía. */
    public static ConstructionCategory automatic(ConstructionType t) {
        return switch (t.getKind()) {
            case LOCAL_GOVERNMENT, DISTRICT_OFFICE, DIPLOMATIC, MOON_COLONY, SYSTEM_BASE -> ADMINISTRATION;
            case HOUSING, HABITAT -> POPULATION;
            case STORAGE -> LOGISTICS;
            case SHIPYARD, DEFENSE -> MILITARY;
            case PRODUCTION -> production(t);
        };
    }

    private static ConstructionCategory production(ConstructionType t) {
        if (t.isExtraction() || PRIMARY_BUILDINGS.contains(t.getProductionBuilding())) {
            return EXTRACTION;
        }
        return REFINING_BUILDINGS.contains(t.getProductionBuilding()) ? REFINING : PRODUCTION;
    }
}
