package com.microgames.fallenempire.battle.entities;

/**
 * Ajuste de potencia de los sensores de un grupo, que elige el jugador en la tarjeta grande. Media es la potencia del
 * sensor; Baja, el 50 %; Alta, el 125 %. Se puede elegir siempre, pero solo actúa con los sensores en Activo
 * (SensorMode.powered); en Pasivo la potencia no actúa (×1, ni la del sensor ni el ajuste). La potencia resultante
 * (IntelFormulas.powerFactor) baja la firma que necesita el radar (más alcance) y multiplica su emisión.
 * Valores PROVISIONALES.
 */
public enum SensorPower {

    LOW("Baja", "Menos potencia: el radar ve menos lejos, pero emite menos (se le detecta peor).",
            0.5),
    NORMAL("Media", "Potencia de serie del radar.", 1.0),
    HIGH("Alta", "Más potencia: el radar ve blancos más pequeños o lejanos, pero emite más.", 1.25);

    /** Ajuste con el que empiezan los grupos. */
    public static final SensorPower INITIAL = NORMAL;

    private final String label;
    private final String description;
    private final double factor;

    SensorPower(String label, String description, double factor) {
        this.label = label;
        this.description = description;
        this.factor = factor;
    }

    public String getLabel() { return label; }
    public String getDescription() { return description; }
    /** Multiplicador de la potencia del sensor. */
    public double factor() { return factor; }

    /** El ajuste guardado, o el inicial (Media) si no hay ninguno. */
    public static SensorPower orDefault(SensorPower power) {
        return power == null ? INITIAL : power;
    }

    /** El ajuste que cuenta con ese modo: el elegido si el modo usa la potencia (Activo); si no, Media. */
    public static SensorPower effective(SensorMode mode, SensorPower power) {
        return SensorMode.orDefault(mode).powered() ? orDefault(power) : NORMAL;
    }
}
