package com.microgames.fallenempire.battle.mechanics.intel;

/**
 * Señal bruta que capta un bando de un grupo enemigo en un tick, por canal: la del mejor observador de cada canal
 * (IntelFormulas.signal: lo que emite el blanco frente a lo que necesita el sensor, ya con el exponente y el tope; 0 si
 * no lo capta). Solo informa (equilibrio): la inteligencia sale de IntelFormulas.target y combine.
 */
public record IntelSignals(double radar, double electronic, double thermal, double zone) {

    public static final IntelSignals NONE = new IntelSignals(0, 0, 0, 0);
}
