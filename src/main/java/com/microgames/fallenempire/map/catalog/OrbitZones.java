package com.microgames.fallenempire.map.catalog;

import java.util.List;
import java.util.Optional;

/**
 * Zona orbital de un planeta (docs/diseno-distritos.md 7.2), sin base de datos: su distancia a la franja habitable de la
 * estrella decide la {@link OrbitBand}. Dentro de la franja, distancia 0; antes, negativa (−1 la órbita de al lado);
 * después, positiva. Una estrella sin franja (púlsar) pone cada órbita en la zona más alejada de su lado: la primera
 * mitad, la más caliente; el resto, la más fría. Si la distancia pasa de las zonas que hay, se queda en la última.
 */
public final class OrbitZones {

    private OrbitZones() {
    }

    /** Distancia de una órbita (1 = la más cercana) a la franja de la estrella, sobre {@code orbits} órbitas. */
    public static int offset(StarType star, int orbit, int orbits, List<OrbitBand> bands) {
        if (star.hasHabitableZone()) {
            if (orbit < star.getHabitableFrom()) {
                return orbit - star.getHabitableFrom();
            }
            return orbit > star.getHabitableTo() ? orbit - star.getHabitableTo() : 0;
        }
        if (bands.isEmpty()) {
            return 0;
        }
        boolean inner = orbit <= (orbits + 1) / 2;
        return inner ? bands.get(0).getOffset() : bands.get(bands.size() - 1).getOffset();
    }

    /** La zona orbital de una órbita; vacío si el catálogo no tiene zonas orbitales. */
    public static Optional<OrbitBand> band(PlaceCatalog c, StarType star, int orbit, int orbits) {
        List<OrbitBand> bands = c.orbits();
        if (bands.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(forOffset(bands, offset(star, orbit, orbits, bands)));
    }

    /** La zona de la franja (distancia 0, o la más cercana a 0); vacío si no hay zonas. */
    public static Optional<OrbitBand> temperate(PlaceCatalog c) {
        return c.orbits().isEmpty() ? Optional.empty() : Optional.of(forOffset(c.orbits(), 0));
    }

    /** La zona con esa distancia; la de los extremos si se pasa; la más cercana si falta alguna en medio. */
    static OrbitBand forOffset(List<OrbitBand> bands, int offset) {
        OrbitBand best = bands.get(0);
        for (OrbitBand b : bands) {
            if (Math.abs(b.getOffset() - offset) < Math.abs(best.getOffset() - offset)) {
                best = b;
            }
        }
        return best;
    }
}
