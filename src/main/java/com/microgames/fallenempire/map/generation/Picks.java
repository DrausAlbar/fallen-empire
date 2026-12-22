package com.microgames.fallenempire.map.generation;

import java.util.Map;
import java.util.Random;

/** Sorteos del generador, todos con el mismo azar y en el orden de sus mapas (deterministas). */
final class Picks {

    private Picks() {
    }

    /** Una clave al azar según su parte (las partes suman 1, en el orden del mapa); null si está vacío. */
    static String pick(Map<String, Double> shares, Random rng) {
        double r = rng.nextDouble();
        double acc = 0;
        String last = null;
        for (Map.Entry<String, Double> e : shares.entrySet()) {
            acc += e.getValue();
            last = e.getKey();
            if (r < acc) {
                return last;
            }
        }
        return last;
    }

    /** Entero al azar entre min y max, ambos incluidos (min si max no pasa de min). */
    static int between(int min, int max, Random rng) {
        return max <= min ? min : min + rng.nextInt(max - min + 1);
    }

    /** Sale con una probabilidad en % (0..100). Siempre consume un número del azar. */
    static boolean chance(double percent, Random rng) {
        return rng.nextDouble() * 100 < percent;
    }
}
