package com.microgames.fallenempire.fleet.rules;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Flota con la que empieza cada imperio, en el sistema de su planeta natal (docs/plan-colonias.md 2.1). Borrador hasta
 * que haya astilleros y coste de las naves (5.1, P5e): dos cazas ligeros para explorar, un destructor y un crucero.
 */
public final class InitialFleet {

    public static final String NAME = "Flota natal";

    private InitialFleet() {
    }

    /** Naves por código de clase; las clases que no existan en el catálogo se saltan. */
    public static Map<String, Integer> ships() {
        Map<String, Integer> out = new LinkedHashMap<>();
        out.put("LIGHT_FIGHTER", 2);
        out.put("DESTROYER", 1);
        out.put("CRUISER", 1);
        return out;
    }
}