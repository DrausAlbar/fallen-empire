package com.microgames.fallenempire.vision.rules;

import java.util.Collection;
import java.util.Set;
import java.util.TreeSet;

/**
 * Visión básica (docs/plan-colonias.md 2.4): un jugador ve los sistemas donde tiene una colonia, una base o una
 * flota; de los demás solo conoce la estrella, el sector y las rutas. El alcance de los sensores y la última
 * información conocida llegan con la inteligencia estratégica (paso 15).
 */
public final class SystemSight {

    private SystemSight() {
    }

    /** Los sistemas vistos: la unión de los sistemas con presencia propia, ordenados. */
    @SafeVarargs
    public static Set<Long> visible(Collection<Long>... presence) {
        Set<Long> out = new TreeSet<>();
        for (Collection<Long> systems : presence) {
            out.addAll(systems);
        }
        return out;
    }
}