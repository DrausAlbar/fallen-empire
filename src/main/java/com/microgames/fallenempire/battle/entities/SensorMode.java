package com.microgames.fallenempire.battle.entities;

/**
 * Modo de los sensores de un grupo, que elige el jugador en la tarjeta grande. Cada modo es una fila de esta tabla:
 * para cambiar lo que hace basta con tocar sus valores. Valores PROVISIONALES.
 *
 *  - quality:  multiplica la calidad del radar (0 = radar apagado). El sensor pasivo escucha siempre.
 *  - emission: multiplica la emisión electrónica de su radar (0 = no emite).
 *  - powered:  si la potencia actúa (la del sensor y el ajuste del jugador, SensorPower). Sin ella, potencia ×1.
 */
public enum SensorMode {

    ACTIVE("Activos", "Activo",
            "Radar encendido: ve la firma de los enemigos con su potencia, pero su emisión electrónica le delata. El "
            + "pasivo sigue escuchando.", 1.0, 1.0, true),
    PASSIVE("Pasivos", "Pasivo",
            "Radar apagado: solo escucha las emisiones enemigas (radares y propulsores) y no emite.", 0.0, 0.0,
            false);

    /** Modo con el que empiezan los grupos: en pasivo, sin delatarse. */
    public static final SensorMode INITIAL = PASSIVE;

    private final String label;
    /** Nombre corto, para los botones de la tarjeta grande. */
    private final String shortLabel;
    private final String description;
    private final double quality;
    private final double emission;
    private final boolean powered;

    SensorMode(String label, String shortLabel, String description, double quality, double emission, boolean powered) {
        this.label = label;
        this.shortLabel = shortLabel;
        this.description = description;
        this.quality = quality;
        this.emission = emission;
        this.powered = powered;
    }

    public String getLabel() { return label; }
    public String getShortLabel() { return shortLabel; }
    public String getDescription() { return description; }
    public double quality() { return quality; }
    public double emission() { return emission; }
    /** Si con este modo el radar está encendido (calidad mayor que 0). */
    public boolean radarOn() { return quality > 0; }
    /** Si con este modo actúa la potencia de los sensores. */
    public boolean powered() { return powered; }

    /** El modo guardado, o el inicial (pasivo) si no hay ninguno. */
    public static SensorMode orDefault(SensorMode mode) {
        return mode == null ? INITIAL : mode;
    }
}
