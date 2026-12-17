package com.microgames.fallenempire.battle.entities;

/**
 * Tipo de equipamiento de una clase de nave (como las armas, pero sin disparar). La propulsión da la velocidad
 * (empuje contra la firma) los sensores, la potencia, el alcance y la onda, y la computadora de tiro de cada arma, sus canales y su adquisición; los demás tipos están previstos.
 */
public enum EquipmentType {
    SENSOR("Sensores", "Sensores"),
    PROPULSION("Propulsión", "Propulsores"),
    /** Una por arma: sus canales de seguimiento y su adquisición (lo que sube la fijación por turno). */
    FIRE_CONTROL("Computadora de tiro", "Computadoras de tiro"),
    MANEUVERING("Sistema de maniobras", "Sistemas de maniobras"),
    SHIELD_GENERATOR("Generador de escudo", "Generadores de escudo");

    private final String label;
    private final String mountLabel;

    EquipmentType(String label, String mountLabel) {
        this.label = label;
        this.mountLabel = mountLabel;
    }

    public String getLabel() { return label; }

    /** Nombre de las monturas de este tipo en la nave ("Propulsores"). */
    public String getMountLabel() { return mountLabel; }
}
