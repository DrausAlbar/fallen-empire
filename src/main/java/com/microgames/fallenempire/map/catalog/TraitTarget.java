package com.microgames.fallenempire.map.catalog;

/** Qué modifica un rasgo de planeta (en %, positivo o negativo). */
public enum TraitTarget {

    NONE("Nada medible (solo su descripción)"),
    HABITABILITY("Habitabilidad"),
    FAMILY_RICHNESS("Riqueza de una familia de recursos"),
    DISTRICT_COUNT("Número de distritos"),
    ENERGY("Rendimiento de la energía");

    private final String label;

    TraitTarget(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
