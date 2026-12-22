package com.microgames.fallenempire.game.rules;

/**
 * Pieza intercambiable del modo colonias (docs/plan-colonias.md 5.3): condición de victoria, forma de resolver los
 * combates, protección, objetivo de asedio o comportamiento de facción. Cada modo de juego elige las suyas; cada
 * familia de piezas tiene su interfaz (que extiende esta) y su registro ({@link ModuleRegistry}).
 */
public interface ColonyModule {

    /** Código estable, único en su registro (se guarda en la partida). */
    String code();

    /** Nombre para el jugador y la herramienta. */
    String name();

    /** Qué hace, en una o dos frases. */
    String description();

    /**
     * Paso del plan que la pone a funcionar en las partidas, o {@code null} si ya funciona. Mientras tenga paso
     * pendiente, la pieza existe (se puede describir y probar), pero la partida aún no la usa.
     */
    default String pendingStep() {
        return null;
    }

    /** Si ya funciona en las partidas. */
    default boolean ready() {
        return pendingStep() == null;
    }
}