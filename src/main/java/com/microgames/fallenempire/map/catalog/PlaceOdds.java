package com.microgames.fallenempire.map.catalog;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.economy.catalog.Resource;

/**
 * La cascada del catálogo de lugares en probabilidades, sin base de datos: qué parte de cada cosa sale en cada nivel
 * (estrellas de un sector, planetas de una estrella y de un sector, tamaños y distritos de un planeta, fuentes de cada
 * familia…). Es lo que el generador hará al azar, contado en promedio: la herramienta lo enseña para equilibrar.
 * Las partes van de 0 a 1.
 */
public final class PlaceOdds {

    private PlaceOdds() {
    }

    /** Parte de cada columna en una fila de pesos (suman 1; vacío si la fila no tiene peso). */
    public static Map<String, Double> shares(PlaceCatalog c, WeightTable table, String row) {
        Map<String, Double> out = new LinkedHashMap<>();
        double total = 0;
        for (String col : c.columns(table)) {
            total += Math.max(0, c.weight(table, row, col));
        }
        if (total <= 0) {
            return out;
        }
        for (String col : c.columns(table)) {
            double w = Math.max(0, c.weight(table, row, col));
            if (w > 0) {
                out.put(col, w / total);
            }
        }
        return out;
    }

    /** Planetas medios de un tipo de estrella (sin lunas). */
    public static double averagePlanets(StarType s) {
        return (s.getMinPlanets() + s.getMaxPlanets()) / 2.0;
    }

    /** Lunas medias de un tipo de planeta. */
    public static double averageMoons(PlanetType p) {
        if (p.getMoonChancePercent() <= 0 || p.getMaxMoons() <= 0) {
            return 0;
        }
        return p.getMoonChancePercent() / 100.0 * (Math.max(1, p.getMinMoons()) + p.getMaxMoons()) / 2.0;
    }

    /** Planetas medios por sistema en un tipo de sector. */
    public static double planetsPerSystem(PlaceCatalog c, String sector) {
        double sum = 0;
        for (Map.Entry<String, Double> e : shares(c, WeightTable.SECTOR_STARS, sector).entrySet()) {
            sum += e.getValue() * c.star(e.getKey()).map(PlaceOdds::averagePlanets).orElse(0.0);
        }
        return sum;
    }

    /** Parte de cada tipo de planeta entre los planetas de un sector (pesa más la estrella con más planetas). */
    public static Map<String, Double> planetsInSector(PlaceCatalog c, String sector) {
        Map<String, Double> acc = new LinkedHashMap<>();
        double total = 0;
        for (Map.Entry<String, Double> star : shares(c, WeightTable.SECTOR_STARS, sector).entrySet()) {
            double planets = star.getValue() * c.star(star.getKey()).map(PlaceOdds::averagePlanets).orElse(0.0);
            for (Map.Entry<String, Double> p : shares(c, WeightTable.STAR_PLANETS, star.getKey()).entrySet()) {
                acc.merge(p.getKey(), planets * p.getValue(), Double::sum);
                total += planets * p.getValue();
            }
        }
        return normalized(c.columns(WeightTable.STAR_PLANETS), acc, total);
    }

    /** Distritos medios de un tipo de planeta (por sus tamaños). */
    public static double averageDistricts(PlaceCatalog c, String planet) {
        double sum = 0;
        for (Map.Entry<String, Double> e : shares(c, WeightTable.PLANET_SIZES, planet).entrySet()) {
            sum += e.getValue() * c.size(e.getKey()).map(PlanetSize::getDistricts).orElse(0);
        }
        return sum;
    }

    /**
     * Probabilidad de que un distrito de un tipo de planeta acabe teniendo cada tipo de distrito: cada tipo sale con su
     * %, si dos se excluyen gana el que va antes por código, y el de reserva queda si no sale ninguno.
     */
    public static Map<String, Double> districtKinds(PlaceCatalog c, String planet) {
        List<DistrictKind> kinds = c.districts();
        Map<String, Double> out = new LinkedHashMap<>();
        double none = 1;
        for (int i = 0; i < kinds.size(); i++) {
            DistrictKind k = kinds.get(i);
            double p = chance(c, planet, k.getCode());
            none *= 1 - p;
            for (int j = 0; j < i; j++) {
                if (excludes(kinds.get(j), k)) {
                    p *= 1 - chance(c, planet, kinds.get(j).getCode());
                }
            }
            out.put(k.getCode(), p);
        }
        double empty = none;
        kinds.stream().filter(DistrictKind::isFallback).findFirst()
                .ifPresent(f -> out.merge(f.getCode(), empty, Double::sum));
        return out;
    }

    /** Fuentes medias de cada familia en un planeta de ese tipo (una por distrito de un tipo con fuente). */
    public static Map<String, Double> sourcesByFamily(PlaceCatalog c, String planet) {
        Map<String, Double> out = new LinkedHashMap<>();
        c.families().forEach(f -> out.put(f.getCode(), 0.0));
        double districts = averageDistricts(c, planet);
        Map<String, Double> kinds = districtKinds(c, planet);
        for (DistrictKind k : c.districts()) {
            double count = districts * kinds.getOrDefault(k.getCode(), 0.0);
            for (Map.Entry<String, Double> r : resourcesOf(c, planet, k).entrySet()) {
                Resource res = c.resources().stream().filter(x -> x.getCode().equals(r.getKey())).findFirst()
                        .orElse(null);
                if (res != null && res.getFamily() != null) {
                    out.merge(res.getFamily().getCode(), count * r.getValue(), Double::sum);
                }
            }
        }
        return out;
    }

    /** Parte de cada recurso en las fuentes de un tipo de distrito de un tipo de planeta (suman 1, o vacío). */
    public static Map<String, Double> resourcesOf(PlaceCatalog c, String planet, DistrictKind kind) {
        Map<String, Double> out = new LinkedHashMap<>();
        List<String> families = kind.sourceFamilyCodes();
        if (families.isEmpty()) {
            return out;
        }
        double total = 0;
        for (Resource r : c.extractable()) {
            if (families.contains(r.getFamily().getCode())) {
                total += Math.max(0, c.weight(WeightTable.PLANET_RESOURCES, planet, r.getCode()));
            }
        }
        if (total <= 0) {
            return out;
        }
        for (Resource r : c.extractable()) {
            double w = Math.max(0, c.weight(WeightTable.PLANET_RESOURCES, planet, r.getCode()));
            if (w > 0 && families.contains(r.getFamily().getCode())) {
                out.put(r.getCode(), w / total);
            }
        }
        return out;
    }

    /** Parte de cada tipo de sector entre los neutrales de una plantilla de galaxia. */
    public static Map<String, Double> neutralSectors(PlaceCatalog c, String galaxy) {
        return shares(c, WeightTable.GALAXY_SECTORS, galaxy);
    }

    // ---------- Piezas ----------

    private static double chance(PlaceCatalog c, String planet, String kind) {
        return Math.min(1, Math.max(0, c.weight(WeightTable.PLANET_DISTRICTS, planet, kind) / 100.0));
    }

    private static boolean excludes(DistrictKind a, DistrictKind b) {
        return a.excludedCodes().contains(b.getCode()) || b.excludedCodes().contains(a.getCode());
    }

    private static Map<String, Double> normalized(List<String> order, Map<String, Double> acc, double total) {
        Map<String, Double> out = new LinkedHashMap<>();
        if (total <= 0) {
            return out;
        }
        for (String code : order) {
            double v = acc.getOrDefault(code, 0.0);
            if (v > 0) {
                out.put(code, v / total);
            }
        }
        return out;
    }
}
