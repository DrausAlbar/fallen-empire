package com.microgames.fallenempire.map.catalog;

import java.util.EnumMap;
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

    /**
     * Parte de cada tipo de planeta en una órbita de una estrella (suman 1): los pesos de la estrella por el factor de
     * la zona orbital (sin zona, solo los de la estrella). Es lo que tira el generador en cada órbita.
     */
    public static Map<String, Double> planetsAt(PlaceCatalog c, String star, String orbit) {
        Map<String, Double> out = new LinkedHashMap<>();
        double total = 0;
        for (String col : c.columns(WeightTable.STAR_PLANETS)) {
            double w = Math.max(0, c.weight(WeightTable.STAR_PLANETS, star, col))
                    * (orbit == null ? 1 : c.factor(WeightTable.ORBIT_PLANETS, orbit, col));
            out.put(col, w);
            total += w;
        }
        if (total <= 0) {
            return new LinkedHashMap<>();
        }
        Map<String, Double> shares = new LinkedHashMap<>();
        for (Map.Entry<String, Double> e : out.entrySet()) {
            if (e.getValue() > 0) {
                shares.put(e.getKey(), e.getValue() / total);
            }
        }
        return shares;
    }

    /**
     * Parte de cada tipo de planeta alrededor de una estrella, contando cada número de planetas (mín..máx, igual de
     * probables) y la zona orbital de cada órbita.
     */
    public static Map<String, Double> planetsOfStar(PlaceCatalog c, StarType s) {
        Map<String, Double> acc = new LinkedHashMap<>();
        double total = 0;
        int min = Math.max(1, s.getMinPlanets());
        int max = Math.max(min, s.getMaxPlanets());
        for (int n = min; n <= max; n++) {
            for (int o = 1; o <= n; o++) {
                String orbit = OrbitZones.band(c, s, o, n).map(OrbitBand::getCode).orElse(null);
                for (Map.Entry<String, Double> p : planetsAt(c, s.getCode(), orbit).entrySet()) {
                    acc.merge(p.getKey(), p.getValue(), Double::sum);
                    total += p.getValue();
                }
            }
        }
        return normalized(c.columns(WeightTable.STAR_PLANETS), acc, total);
    }

    /** Parte de cada tipo de planeta entre los planetas de un sector (pesa más la estrella con más planetas). */
    public static Map<String, Double> planetsInSector(PlaceCatalog c, String sector) {
        Map<String, Double> acc = new LinkedHashMap<>();
        double total = 0;
        for (Map.Entry<String, Double> star : shares(c, WeightTable.SECTOR_STARS, sector).entrySet()) {
            StarType s = c.star(star.getKey()).orElse(null);
            if (s == null) {
                continue;
            }
            double planets = star.getValue() * averagePlanets(s);
            for (Map.Entry<String, Double> p : planetsOfStar(c, s).entrySet()) {
                acc.merge(p.getKey(), planets * p.getValue(), Double::sum);
                total += planets * p.getValue();
            }
        }
        return normalized(c.columns(WeightTable.STAR_PLANETS), acc, total);
    }

    /** Distritos medios de un tipo de planeta (por sus tamaños y su factor de distritos; sin rasgos). */
    public static double averageDistricts(PlaceCatalog c, String planet) {
        PlanetType type = c.planet(planet).orElse(null);
        if (type == null) {
            return 0;
        }
        double sum = 0;
        for (Map.Entry<String, Double> e : shares(c, WeightTable.PLANET_SIZES, planet).entrySet()) {
            sum += e.getValue() * c.size(e.getKey()).map(s -> DistrictRules.districtAverage(s, type)).orElse(0.0);
        }
        return sum;
    }

    /** Probabilidad (0..1) de que un planeta de ese tipo sea habitable en la órbita templada, sin rasgos. */
    public static double habitableChance(PlaceCatalog c, String planet) {
        return c.planet(planet).map(p -> DistrictRules.habitableChance(p, null, List.of())).orElse(0.0);
    }

    /**
     * Parte de los planetas de un sector que son habitables (sin contar las lunas ni los rasgos): cada tipo con la zona
     * orbital donde sale.
     */
    public static double habitableInSector(PlaceCatalog c, String sector) {
        double habitable = 0;
        double total = 0;
        for (Map.Entry<String, Double> star : shares(c, WeightTable.SECTOR_STARS, sector).entrySet()) {
            StarType s = c.star(star.getKey()).orElse(null);
            if (s != null) {
                double planets = star.getValue() * averagePlanets(s);
                habitable += planets * habitableOfStar(c, s);
                total += planets;
            }
        }
        return total <= 0 ? 0 : habitable / total;
    }

    /** Parte de los planetas de una estrella que son habitables, contando cada número de planetas y cada órbita. */
    static double habitableOfStar(PlaceCatalog c, StarType s) {
        double habitable = 0;
        int orbits = 0;
        int min = Math.max(1, s.getMinPlanets());
        int max = Math.max(min, s.getMaxPlanets());
        for (int n = min; n <= max; n++) {
            for (int o = 1; o <= n; o++) {
                OrbitBand band = OrbitZones.band(c, s, o, n).orElse(null);
                for (Map.Entry<String, Double> p : planetsAt(c, s.getCode(), band == null ? null : band.getCode())
                        .entrySet()) {
                    habitable += p.getValue() * c.planet(p.getKey())
                            .map(t -> DistrictRules.habitableChance(t, band, List.of())).orElse(0.0);
                }
                orbits++;
            }
        }
        return habitable / orbits;
    }

    /** Parte de cada clima entre los distritos de un tipo de planeta (suman 1), habitables o no; sin órbita ni rasgos. */
    public static Map<String, Double> climates(PlaceCatalog c, String planet) {
        double chance = habitableChance(c, planet);
        Map<String, Double> out = new LinkedHashMap<>();
        DistrictRules.climates(c, planet, true, null, null).forEach((z, p) -> add(out, z, p * chance));
        DistrictRules.climates(c, planet, false, null, null).forEach((z, p) -> add(out, z, p * (1 - chance)));
        return out;
    }

    /** Parte de cada terreno entre los distritos de un tipo de planeta (suman 1): los de cada uno de sus climas. */
    public static Map<String, Double> districtKinds(PlaceCatalog c, String planet) {
        Map<String, Double> acc = new LinkedHashMap<>();
        climates(c, planet).forEach((climate, share) -> DistrictRules.terrains(c, planet, climate)
                .forEach((terrain, t) -> add(acc, terrain, share * t)));
        return normalized(c.codes(PlaceKind.DISTRICT), acc, 1);
    }

    /**
     * Parte de cada urbanizabilidad entre los distritos de un tipo de planeta (suman 1): sus climas por sus terrenos, sin
     * órbita, rasgos ni características.
     */
    public static Map<Urbanizability, Double> urbanizability(PlaceCatalog c, String planet) {
        Map<Urbanizability, Double> out = new EnumMap<>(Urbanizability.class);
        climates(c, planet).forEach((rolled, share) -> DistrictRules.terrains(c, planet, rolled).forEach((terrain, t) -> {
            String climate = c.district(terrain).map(k -> DistrictRules.climateOf(k, rolled)).orElse(rolled);
            out.merge(DistrictRules.urbanizability(c, terrain, List.of(climate)), t * share, Double::sum);
        }));
        return out;
    }

    /** Yacimientos medios de cada familia en un planeta de ese tipo, por sus climas y terrenos (sin los que imponen las
     * costas). */
    public static Map<String, Double> sourcesByFamily(PlaceCatalog c, String planet) {
        Map<String, Double> out = new LinkedHashMap<>();
        c.families().forEach(f -> out.put(f.getCode(), 0.0));
        double districts = averageDistricts(c, planet);
        climates(c, planet).forEach((rolled, share) -> DistrictRules.terrains(c, planet, rolled).forEach((terrain, t) ->
                c.district(terrain).ifPresent(k -> {
                    double count = districts * share * t * DistrictRules.averageDeposits(k);
                    DistrictRules.families(c, terrain, List.of(DistrictRules.climateOf(k, rolled)))
                            .forEach((f, p) -> out.merge(f, count * p, Double::sum));
                })));
        return out;
    }

    /** Yacimientos medios de cada recurso en un planeta de ese tipo. */
    public static Map<String, Double> sourcesByResource(PlaceCatalog c, String planet) {
        Map<String, Double> out = new LinkedHashMap<>();
        sourcesByFamily(c, planet).forEach((family, count) -> resourcesOf(c, planet, family)
                .forEach((resource, p) -> add(out, resource, count * p)));
        return out;
    }

    /**
     * Parte de cada recurso entre los yacimientos de una familia en un tipo de planeta (suman 1): los pesos del planeta; a
     * partes iguales si no tiene ninguno para ella (vacío si la familia no tiene recursos).
     */
    public static Map<String, Double> resourcesOf(PlaceCatalog c, String planet, String family) {
        List<String> codes = c.extractable(family).stream().map(Resource::getCode).toList();
        Map<String, Double> weights = new LinkedHashMap<>();
        double total = 0;
        for (String r : codes) {
            double w = Math.max(0, c.weight(WeightTable.PLANET_RESOURCES, planet, r));
            weights.put(r, w);
            total += w;
        }
        if (total > 0) {
            return normalized(codes, weights, total);
        }
        codes.forEach(r -> weights.put(r, 1.0));
        return normalized(codes, weights, codes.size());
    }

    /** Parte de cada tipo de sector entre los neutrales de una plantilla de galaxia. */
    public static Map<String, Double> neutralSectors(PlaceCatalog c, String galaxy) {
        return shares(c, WeightTable.GALAXY_SECTORS, galaxy);
    }

    // ---------- Piezas ----------

    private static void add(Map<String, Double> acc, String code, double share) {
        if (share > 0) {
            acc.merge(code, share, Double::sum);
        }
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
