package com.microgames.fallenempire.map.generation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceOdds;
import com.microgames.fallenempire.map.catalog.RichnessLevel;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Source;

/**
 * Fuente de un distrito: el recurso sale de los pesos del tipo de planeta (solo los de las familias del tipo de
 * distrito; a partes iguales si el planeta no tiene pesos para ellas) y la riqueza, de la del sector para su familia
 * con un poco de azar, redondeada al nivel de riqueza más cercano.
 */
final class SourcePicker {

    /** Desviación del azar de la riqueza (logarítmica): con 100 % de riqueza, la mayoría cae entre Pobre y Rico. */
    static final double RICHNESS_SPREAD = 0.35;

    private SourcePicker() {
    }

    /** Fuente al azar; null si el tipo de distrito no trae fuente o no hay recursos de sus familias. */
    static Source pick(PlaceCatalog c, String planetType, DistrictKind kind, Map<String, Integer> richness,
                       Random rng) {
        if (kind.sourceFamilyCodes().isEmpty()) {
            return null;
        }
        Map<String, Double> shares = PlaceOdds.resourcesOf(c, planetType, kind);
        if (shares.isEmpty()) {
            shares = even(c, kind.sourceFamilyCodes());
        }
        String resource = Picks.pick(shares, rng);
        if (resource == null) {
            return null;
        }
        return of(c, kind.getCode(), resource, percentFor(c, resource, richness), rng);
    }

    /** Fuente de un recurso dado, con la riqueza en % al azar alrededor de {@code percent}. */
    static Source of(PlaceCatalog c, String kindCode, String resource, double percent, Random rng) {
        RichnessLevel level = level(c, percent * Math.exp(rng.nextGaussian() * RICHNESS_SPREAD));
        return new Source(kindCode, resource, level.getCode(), level.getYieldPercent());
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

    private static Map<String, Double> even(PlaceCatalog c, List<String> families) {
        List<Resource> list = c.extractable().stream().filter(r -> families.contains(r.getFamily().getCode())).toList();
        Map<String, Double> out = new LinkedHashMap<>();
        list.forEach(r -> out.put(r.getCode(), 1.0 / list.size()));
        return out;
    }
}
