package com.microgames.fallenempire.battle.entities;

/**
 * Frecuencia de los sensores, que da su alcance: cuánto se conserva de su ganancia por cada zona de distancia
 * (falloff). Alta frecuencia, corto alcance; media, medio; baja, largo. La potencia (ShipClass.sensors) da la
 * velocidad y el tipo de onda (WaveType), qué firmas ven bien. Antes eran proximidad (0,35), largo alcance (0,8) y
 * red de mando (0,82): BattleSchemaCleanup.remapSensorTypes los pasa a alta, baja y baja.
 */
public enum SensorType {
    HIGH_FREQUENCY("Alta frecuencia",
            "Corto alcance: ve con detalle lo que tiene cerca, pero pierde la señal enseguida.", 0.35),
    MEDIUM_FREQUENCY("Media frecuencia",
            "Alcance medio: buen detalle de cerca y aún ve algo a varias zonas.", 0.6),
    LOW_FREQUENCY("Baja frecuencia",
            "Largo alcance: sitúa blancos lejanos, aunque con menos detalle.", 0.8);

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
