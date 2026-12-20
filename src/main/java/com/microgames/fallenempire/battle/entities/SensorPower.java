package com.microgames.fallenempire.battle.entities;

/**
 * Ajuste de potencia de los sensores de un grupo, que elige el jugador en la tarjeta grande. Normal es la potencia del
 * sensor; Baja, el 50 %; Alta, el 125 %. Se puede elegir siempre, pero solo actúa con los sensores en Activo
 * (SensorMode.powered); en Pasivo la potencia no actúa (×1, ni la del sensor ni el ajuste). La potencia resultante
 * (IntelFormulas.powerFactor) sube la frecuencia, baja la firma que necesita el sensor y multiplica su emisión.
 * Valores PROVISIONALES.
 */
public enum SensorPower {

    LOW("Baja", "Menos potencia: escanea más despacio y ve menos lejos, pero emite menos (se le detecta peor).",
            0.5),
    NORMAL("Normal", "Potencia de serie del sensor.", 1.0),
    HIGH("Alta", "Más potencia: escanea más deprisa y ve blancos más débiles o lejanos, pero emite más.", 1.25);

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

    /** El ajuste guardado, o el inicial (Normal) si no hay ninguno. */
    public static SensorPower orDefault(SensorPower power) {
        return power == null ? INITIAL : power;
    }

    /** El ajuste que cuenta con ese modo: el elegido si el modo usa la potencia (Activo); si no, Normal. */
    public static SensorPower effective(SensorMode mode, SensorPower power) {
        return SensorMode.orDefault(mode).powered() ? orDefault(power) : NORMAL;
    }
}
