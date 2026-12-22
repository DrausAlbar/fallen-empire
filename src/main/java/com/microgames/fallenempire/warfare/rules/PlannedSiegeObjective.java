package com.microgames.fallenempire.warfare.rules;

/**
 * Objetivo de asedio descrito por sus datos, mientras su lógica (requisitos y duración del asedio) no exista: la
 * escribe el paso que lo pone a funcionar, y entonces pasa a tener su propia clase.
 */
record PlannedSiegeObjective(String code, String name, String description, SiegeEffects effects,
                             String pendingStep) implements SiegeObjective {
}