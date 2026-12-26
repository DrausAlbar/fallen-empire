package com.microgames.fallenempire.map.generation;

import java.util.List;
import java.util.Map;
import java.util.Random;

import com.microgames.fallenempire.map.catalog.DistrictRules;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceOdds;
import com.microgames.fallenempire.map.catalog.RichnessLevel;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Source;

/**
 * Un yacimiento: su familia sale de los pesos del terreno, sin las que no hay en su clima; su recurso, de los del tipo de
 * planeta entre los de esa familia (a partes iguales si no tiene ninguno), y la riqueza, de la del sector para su familia
 * con un poco de azar, redondeada al nivel de riqueza más cercano.
 */
final class SourcePicker {

    /** Desviación del azar de la riqueza (logarítmica): con 100 % de riqueza, la mayoría cae entre Pobre y Rico. */
    static final double RICHNESS_SPREAD = 0.35;

    private SourcePicker() {
    }

    /** Recurso al azar para un yacimiento de un distrito con ese terreno y esas zonas; null si no le quedan familias o la suya, recursos. */
    static String resource(PlaceCatalog c, String planetType, String terrain, List<String> zones, Random rng) {
        String family = Picks.pick(DistrictRules.families(c, terrain, zones), rng);
        return family == null ? null : Picks.pick(PlaceOdds.resourcesOf(c, planetType, family), rng);
    }

    /** Yacimiento de un recurso en un cupo, con la riqueza en % al azar alrededor de {@code percent}. */
    static Source of(PlaceCatalog c, int slot, String kindCode, String resource, double percent, Random rng) {
        RichnessLevel level = level(c, percent * Math.exp(rng.nextGaussian() * RICHNESS_SPREAD));
        return new Source(slot, kindCode, resource, level.getCode(), level.getYieldPercent());
    }

    /** Riqueza en % del recurso según su familia (100 si no consta). */
    static double percentFor(PlaceCatalog c, String resource, Map<String, Integer> richness) {
        String family = c.extractable().stream().filter(r -> r.getCode().equals(resource)).findFirst()
                .map(r -> r.getFamily().getCode()).orElse("");
        return richness.getOrDefault(family, 100);
    }

    /** Nivel cuyo rendimiento está más cerca (en proporción) de un %. */
    static RichnessLevel level(PlaceCatalog c, double percent) {
        RichnessLevel best = null;
        double bestGap = Double.MAX_VALUE;
        for (RichnessLevel l : c.richness()) {
            if (l.getYieldPercent() <= 0) {
                continue;
            }
            double gap = Math.abs(Math.log(Math.max(percent, 1) / l.getYieldPercent()));
            if (gap < bestGap) {
                bestGap = gap;
                best = l;
            }
        }
        if (best == null) {
            throw new IllegalStateException("No hay niveles de riqueza con rendimiento.");
        }
        return best;
    }
}
