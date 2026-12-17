package com.microgames.fallenempire.battle.entities;

/**
 * Tipo de onda de unos sensores: qué firmas ven bien (InfoFormulas.waveFactor). Con la firma del blanco igual al
 * valor de la onda se gana toda la información posible; con firmas menores, menos. La onda corta lo ve todo; la
 * profunda, solo las naves grandes.
 */
public enum WaveType {
    SHORT("Onda corta", "Ve con detalle hasta los cazas más pequeños.", 8),
    MEDIUM("Onda media", "Ve bien desde los destructores; a los cazas, a medias.", 25),
    LONG("Onda larga", "Ve bien desde los cruceros; a los cazas apenas los distingue.", 40),
    DEEP("Onda profunda", "Hecha para naves grandes: las naves pequeñas casi no le devuelven señal.", 60);

    private final String label;
    private final String description;
    private final double wavelength;

    WaveType(String label, String description, double wavelength) {
        this.label = label;
        this.description = description;
        this.wavelength = wavelength;
    }

    public String getLabel() { return label; }
    public String getDescription() { return description; }

    /** Firma que la onda ve sin pérdida (factor de onda 1). */
    public double getWavelength() { return wavelength; }
}
