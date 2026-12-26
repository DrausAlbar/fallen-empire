package com.microgames.fallenempire.colony.catalog;

/** Lo que cambia un modificador de zona ({@link ConstructionModifier}) en un edificio. */
public enum ModifierEffect {
    /** Lo que produce: extracción y lotes de receta (la velocidad de trabajo del edificio). */
    PRODUCTION("Producción"),
    /** La población que aloja. */
    HOUSING("Viviendas"),
    /** La energía que genera (no la que consume). */
    ENERGY("Energía generada");

    private final String label;

    ModifierEffect(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
