package com.microgames.fallenempire.battle.entities;

/**
 * Modo de los sensores de un grupo, que elige el jugador en la tarjeta grande. Cada modo es una fila de esta tabla:
 * para cambiar lo que hace basta con tocar sus multiplicadores. Valores PROVISIONALES.
 *
 *  - quality: multiplica la calidad de su detección (y con ella el objetivo de inteligencia que da).
 *  - speed:   multiplica su frecuencia de onda (la velocidad a la que gana inteligencia).
 *  - emission: multiplica la emisión de sus sensores, que sube su propia firma (0 = no emite).
 */
public enum SensorMode {

    ACTIVE("Activos", "Activo",
            "Los sensores emiten: detectan con toda su capacidad, pero la emisión sube la firma del grupo.",
            1.0, 1.0, 1.0),
    PASSIVE("Pasivos", "Pasivo",
            "Solo escuchan: no emiten (la firma no sube), pero pierden la mitad de su potencia y detectan "
            + "más despacio.", 0.5, 0.5, 0.0);

    /** Modo con el que empiezan los grupos: en pasivo, sin delatarse. */
    public static final SensorMode INITIAL = PASSIVE;

    private final String label;
    /** Nombre corto, para los botones de la tarjeta grande. */
    private final String shortLabel;
    private final String description;
    private final double quality;
    private final double speed;
    private final double emission;

    SensorMode(String label, String shortLabel, String description, double quality, double speed, double emission) {
        this.label = label;
        this.shortLabel = shortLabel;
        this.description = description;
        this.quality = quality;
        this.speed = speed;
        this.emission = emission;
    }

    public String getLabel() { return label; }
    public String getShortLabel() { return shortLabel; }
    public String getDescription() { return description; }
    public double quality() { return quality; }
    public double speed() { return speed; }
    public double emission() { return emission; }

    /** El modo guardado, o el inicial (pasivo) si no hay ninguno. */
    public static SensorMode orDefault(SensorMode mode) {
        return mode == null ? INITIAL : mode;
    }
}
