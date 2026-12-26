package com.microgames.fallenempire.map.catalog.seed;

import java.util.Map;

import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.DistrictZone;
import com.microgames.fallenempire.map.catalog.PlaceCatalogLoader;

/**
 * Notas de climas, características y terrenos que decían lo que cambiaba antes de las bonificaciones del 26-12-2026
 * (docs/diseno-distritos.md 5.2). Solo cambia las que siguen igual.
 */
final class PlaceNotes {

    static final String ARID = "Viviendas; granjas −20 %, plantas solares +20 %.";
    static final String EXPOSED = "Mucha luz de la estrella: plantas solares +20 %, granjas −20 %.";
    static final String FERTILE = "Granjas +20 %.";
    static final String GEYSERS = "Gases que salen del suelo, agua y algún mineral. Permite la planta geotérmica.";

    static final String ASTEROIDS = "Rocas sueltas de un cinturón o de unos anillos: nadie vive en ellas.";

    private static final Map<String, String> CHANGES = Map.of(
            "Viviendas; granjas con menos rendimiento; solar +20 %.", ARID,
            "Viviendas; granjas con menos rendimiento.", ARID,
            "Solar +50 % (según la estrella).", EXPOSED,
            "Mucha luz de la estrella. De momento sin efecto.", EXPOSED,
            "Granjas +50 %.", FERTILE,
            "Gases que salen del suelo, agua y algún mineral.", GEYSERS,
            "Rocas sueltas de un cinturón o de unos anillos: minas +20 %; nadie vive en ellas.", ASTEROIDS);

    private PlaceNotes() {
    }

    static void ensure(PlaceCatalogLoader.Repos r) {
        for (DistrictZone z : r.zones().findAll()) {
            if (CHANGES.containsKey(z.getNotes())) {
                z.setNotes(CHANGES.get(z.getNotes()));
                r.zones().save(z);
            }
        }
        for (DistrictKind d : r.districts().findAll()) {
            if (CHANGES.containsKey(d.getNotes())) {
                d.setNotes(CHANGES.get(d.getNotes()));
                r.districts().save(d);
            }
        }
    }
}
