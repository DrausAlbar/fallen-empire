package com.microgames.fallenempire.battle.entities;

/**
 * Canal de seguimiento de una Computadora de tiro: cada uno sigue un blanco y solo hay barra de fijación sobre los
 * blancos que sigue algún canal. Se eligen en este orden cada turno.
 */
public enum TrackingChannel {
    /** El blanco donde el arma haría más daño esperado. Solo cambia si otro es un 25 % mejor. */
    PRIORITY("Prioritario"),
    /** El blanco que se fija más rápido (información, exposición y onda del sensor). Solo cambia si otro es un 25 % mejor. */
    OPPORTUNITY("Oportunidad"),
    /** Mantiene su blanco mientras se le vea y esté a alcance; libre, adopta el de más barra de los otros canales. */
    SUSTAINED("Sostenido");

    private final String label;

    TrackingChannel(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
