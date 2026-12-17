package com.microgames.fallenempire.battle.entities;

/**
 * Alcance de los sensores de una clase de nave: cuánto se conserva de su ganancia por cada zona de distancia
 * (falloff). La potencia (ShipClass.sensors) da la velocidad y el tipo de onda (WaveType), qué firmas ven bien: los de proximidad ven muy bien de cerca y nada de lejos, los de largo
 * alcance ven lejos pero con poco detalle. El nombre y la descripción son para mostrar la ficha de la nave.
 */
public enum SensorType {
    PROXIMITY("Sensores de proximidad",
            "Barrido activo de corto alcance: identifica lo que tiene cerca, pero pierde la señal enseguida.", 0.35),
    LONG_RANGE("Matriz de largo alcance",
            "Antenas pasivas de gran apertura: sitúan blancos lejanos, pero sin detalle.", 0.8),
    COMMAND_NETWORK("Red de mando",
            "Matriz de largo alcance enlazada con la flota: algo más precisa que la de un crucero.", 0.82);

    private final String label;
    private final String description;
    private final double falloff;

    SensorType(String label, String description, double falloff) {
        this.label = label;
        this.description = description;
        this.falloff = falloff;
    }

    public String getLabel() { return label; }
    public String getDescription() { return description; }

    /** Fracción de la potencia que se conserva por cada zona de distancia. */
    public double getFalloff() { return falloff; }
}
