package com.microgames.fallenempire.game.engine;

/**
 * Una pieza del pulso estratégico: un bean en el paquete de su mecánica. Se ejecutan por etapa
 * ({@link PulseStage}) y, dentro de la misma etapa, por código.
 */
public interface PulseStep {

    PulseStage stage();

    /** Código único, que fija el orden dentro de la etapa. */
    String code();

    void run(PulseContext context);
}