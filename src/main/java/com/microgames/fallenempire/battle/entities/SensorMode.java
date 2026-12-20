package com.microgames.fallenempire.battle.entities;

/**
 * Modo de los sensores de un grupo, que elige el jugador en la tarjeta grande. Cada modo es una fila de esta tabla:
 * para cambiar lo que hace basta con tocar sus valores. Valores PROVISIONALES.
 *
 *  - quality:  multiplica la calidad de su detección (y con ella el objetivo de inteligencia que da).
 *  - emission: multiplica la emisión de sus sensores, que sube su propia firma (0 = no emite).
 *  - powered:  si la potencia actúa (la del sensor y el ajuste del jugador, SensorPower). Sin ella, potencia ×1.
 *
 * El modo no cambia la frecuencia de onda: la velocidad solo la cambia la potencia.
 */
public enum SensorMode {

    ACTIVE("Activos", "Activo",
            "Los sensores emiten: actúa su potencia (más frecuencia y ven blancos más débiles), pero la emisión sube "
            + "la firma del grupo.", 1.0, 1.0, true),
    PASSIVE("Pasivos", "Pasivo",
            "Solo escuchan: no emiten (la firma no sube), pero ven peor y su potencia no actúa.", 0.5, 0.0, false),
    /**
     * Solo lo fijan las misiones (el reconocimiento en destino), el jugador no lo puede elegir: ven como en Activo a la
     * potencia que fije la misión, pero sin emitir.
     */
    LISTENING("Escucha", "Escucha",
            "Solo en misiones: ven como los activos, a la potencia que fija la misión, pero sin emitir (la firma no "
            + "sube).", 1.0, 0.0, true, false);

    /** Modo con el que empiezan los grupos: en pasivo, sin delatarse. */
    public static final SensorMode INITIAL = PASSIVE;

    private final String label;
    /** Nombre corto, para los botones de la tarjeta grande. */
    private final String shortLabel;
    private final String description;
    private final double quality;
    private final double emission;
    private final boolean powered;
    /** El jugador lo puede elegir en la tarjeta grande (los modos de misión, no). */
    private final boolean selectable;

    SensorMode(String label, String shortLabel, String description, double quality, double emission, boolean powered) {
        this(label, shortLabel, description, quality, emission, powered, true);
    }

    SensorMode(String label, String shortLabel, String description, double quality, double emission, boolean powered,
               boolean selectable) {
        this.label = label;
        this.shortLabel = shortLabel;
        this.description = description;
        this.quality = quality;
        this.emission = emission;
        this.powered = powered;
        this.selectable = selectable;
    }

    /** El jugador lo puede elegir (los modos que solo fijan las misiones, no). */
    public boolean selectable() { return selectable; }

    public String getLabel() { return label; }
    public String getShortLabel() { return shortLabel; }
    public String getDescription() { return description; }
    public double quality() { return quality; }
    public double emission() { return emission; }
    /** Si con este modo actúa la potencia de los sensores. */
    public boolean powered() { return powered; }

    /** El modo guardado, o el inicial (pasivo) si no hay ninguno. */
    public static SensorMode orDefault(SensorMode mode) {
        return mode == null ? INITIAL : mode;
    }
}
