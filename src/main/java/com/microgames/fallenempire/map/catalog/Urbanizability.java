package com.microgames.fallenempire.map.catalog;

/**
 * Cuánto se puede urbanizar un distrito (docs/diseno-distritos.md 3): la base la pone su clima y la cambian el terreno y
 * las características ({@link DistrictRules#urbanizability}). Solo limita dónde vive y
 * se gobierna la gente (viviendas, hábitats y edificios políticos); la industria no la mira.
 */
public enum Urbanizability {

    /** Nadie puede vivir: solo industria y extracción. */
    NONE("Nula"),
    /** Solo hábitats cerrados. */
    LOW("Baja"),
    /** Viviendas y hábitats. */
    MEDIUM("Media"),
    /** También edificios políticos. */
    HIGH("Alta");

    private final String label;

    Urbanizability(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** Tantos niveles más (o menos, si es negativo), sin salirse de la escala. */
    public Urbanizability shifted(int steps) {
        return values()[Math.max(0, Math.min(values().length - 1, ordinal() + steps))];
    }

    public boolean atLeast(Urbanizability other) {
        return ordinal() >= other.ordinal();
    }
}
