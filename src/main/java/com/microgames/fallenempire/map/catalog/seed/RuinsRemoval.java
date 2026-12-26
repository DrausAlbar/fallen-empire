package com.microgames.fallenempire.map.catalog.seed;

import java.util.List;

import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;
import com.microgames.fallenempire.map.catalog.PlaceWeight;

/**
 * La característica Ruinas ya no existe (26-12-2026, decisión del usuario). Nunca llegó a salir: no tenía probabilidad en
 * ningún planeta, así que ningún mapa la lleva. La quita de un catálogo ya cargado mientras siga con las notas del borrador
 * y sin ninguna probabilidad; si el personal la usa, se queda.
 */
final class RuinsRemoval {

    static final String CODE = "ZON11";
    static final String NOTES = "Restos del Imperio Caído: permite la excavación de ruinas. Saldrá con el rasgo Ruinas "
            + "imperiales.";

    private RuinsRemoval() {
    }

    static void ensure(PlaceCatalogLoader.Repos r) {
        r.zones().findByCode(CODE).filter(z -> NOTES.equals(z.getNotes())).ifPresent(z -> {
            List<PlaceWeight> weights = r.weights().findAll().stream()
                    .filter(w -> CODE.equals(w.getColumnCode()) || CODE.equals(w.getRowCode())).toList();
            if (weights.stream().allMatch(w -> w.getValue() == 0)) {
                r.weights().deleteAll(weights);
                r.zones().delete(z);
            }
        });
    }
}
