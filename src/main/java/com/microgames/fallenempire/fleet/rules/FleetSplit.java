package com.microgames.fallenempire.fleet.rules;

import java.util.Map;

/** Dividir una flota (docs/plan-colonias.md 5.3): se separa una parte y en la original queda al menos una nave. */
public final class FleetSplit {

    private FleetSplit() {
    }

    /** Por qué no se puede sacar {@code take} de {@code have} (naves por clase), o {@code null} si se puede. */
    public static String problem(Map<String, Integer> have, Map<String, Integer> take) {
        int taken = 0;
        for (Map.Entry<String, Integer> e : take.entrySet()) {
            int n = e.getValue();
            if (n < 0) {
                return "Las cantidades no pueden ser negativas.";
            }
            if (n > have.getOrDefault(e.getKey(), 0)) {
                return "La flota no tiene tantas naves de esa clase.";
            }
            taken += n;
        }
        if (taken == 0) {
            return "Elige qué naves separar.";
        }
        int total = have.values().stream().mapToInt(Integer::intValue).sum();
        if (taken >= total) {
            return "En la flota tiene que quedar al menos una nave.";
        }
        return null;
    }
}