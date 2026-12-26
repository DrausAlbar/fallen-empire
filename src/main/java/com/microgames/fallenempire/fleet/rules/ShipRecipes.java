package com.microgames.fallenempire.fleet.rules;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Naves con receta propia, decidida a mano: su borrador es este y no el que sale de su valor ({@link ShipCostDraft}).
 * Pura.
 */
public final class ShipRecipes {

    public static final String LIGHT_HAULER = "HAULER_LIGHT";

    /** Carguero ligero (26-12-2026, decisión del usuario): 12 mercancías, 77 unidades. */
    private static final ShipCostDraft.Draft LIGHT_HAULER_COST = new ShipCostDraft.Draft(3600, 3000, 0.9, inputs(
            "RES031", 10,   // casco: placas de naves
            "RES029", 16,   // bodega: placas metálicas
            "RES030", 10,   // bodega: materiales estructurales
            "RES032", 10,   // mecánica: piezas mecánicas
            "RES056", 3,    // motor: propulsores
            "RES055", 4,    // motor: combustible espacial
            "RES033", 8,    // electricidad: componentes eléctricos
            "RES026", 6,    // interior: productos sintéticos
            "RES043", 4,    // refrigeración: refrigerantes
            "RES034", 4,    // cabina: componentes electrónicos
            "RES058", 1,    // cabina: computadoras
            "RES057", 1));  // cabina: sensores

    private static final Map<String, ShipCostDraft.Draft> BY_CLASS = Map.of(LIGHT_HAULER, LIGHT_HAULER_COST);

    private ShipRecipes() {
    }

    /** El coste escrito de esa clase, o vacío si sale de su valor. */
    public static Optional<ShipCostDraft.Draft> of(String classCode) {
        return classCode == null ? Optional.empty() : Optional.ofNullable(BY_CLASS.get(classCode));
    }

    private static Map<String, Integer> inputs(Object... pairs) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            out.put((String) pairs[i], (Integer) pairs[i + 1]);
        }
        return Collections.unmodifiableMap(out);
    }
}
