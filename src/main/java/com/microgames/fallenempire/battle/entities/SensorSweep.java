package com.microgames.fallenempire.battle.entities;

/**
 * Barrido del radar de un grupo, que elige el jugador en la tarjeta grande. Amplio: barre rápido, pero solo ve bien
 * los blancos grandes. Enfocado: el cono se estrecha (ve blancos más pequeños o más lejanos) y barre más despacio.
 * Valores PROVISIONALES (docs/diseno-sensores.md).
 *
 *  - coneFactor:  multiplica el cono del radar (la firma que necesita para ver).
 *  - speedFactor: multiplica la velocidad de escaneo.
 */
public enum SensorSweep {

    WIDE("Amplio", "Barre rápido todo el frente, pero solo ve bien los blancos grandes.", 1.0, 1.0),
    FOCUSED("Enfocado", "Estrecha la amplitud: ve blancos 4 veces más pequeños o más lejanos, pero barre a la mitad de "
            + "velocidad.", 0.25, 0.5);

    /** Barrido con el que empiezan los grupos. */
    public static final SensorSweep INITIAL = WIDE;

    private final String label;
    private final String description;
    private final double coneFactor;
    private final double speedFactor;

    SensorSweep(String label, String description, double coneFactor, double speedFactor) {
        this.label = label;
        this.description = description;
        this.coneFactor = coneFactor;
        this.speedFactor = speedFactor;
    }

    public String getLabel() { return label; }
    public String getDescription() { return description; }
    public double coneFactor() { return coneFactor; }
    public double speedFactor() { return speedFactor; }

    /** El barrido guardado, o el inicial (Amplio) si no hay ninguno. */
    public static SensorSweep orDefault(SensorSweep sweep) {
        return sweep == null ? INITIAL : sweep;
    }
}
