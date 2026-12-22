package com.microgames.fallenempire.map.generation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceOdds;
import com.microgames.fallenempire.map.catalog.PlanetSize;
import com.microgames.fallenempire.map.catalog.PlanetType;
import com.microgames.fallenempire.map.catalog.StarType;
import com.microgames.fallenempire.map.catalog.TraitTarget;
import com.microgames.fallenempire.map.catalog.TraitType;
import com.microgames.fallenempire.map.catalog.WeightTable;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Source;
import com.microgames.fallenempire.map.generation.Work.Body;
import com.microgames.fallenempire.map.generation.Work.District;

/**
 * Planetas y lunas de un sistema: cuántos (de su estrella; al menos uno, para que el sistema pueda tener todos los
 * recursos), su tipo, su tamaño, sus rasgos (cada uno con su %), sus distritos con sus fuentes y sus lunas. Los rasgos
 * se aplican al generar: habitabilidad (puntos), número de distritos (%) y riqueza de una familia (%); los de energía
 * los leerá la economía.
 */
final class BodyGenerator {

    static final int MIN_PLANETS = 1;

    private BodyGenerator() {
    }

    static List<Body> planets(PlaceCatalog c, StarType star, Map<String, Integer> richness, Random rng) {
        int count = Math.max(MIN_PLANETS, Picks.between(star.getMinPlanets(), star.getMaxPlanets(), rng));
        Map<String, Double> types = PlaceOdds.shares(c, WeightTable.STAR_PLANETS, star.getCode());
        List<Body> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String type = types.isEmpty() ? firstSurfaceType(c) : Picks.pick(types, rng);
            Body planet = body(c, type, richness, rng);
            PlanetType pt = c.planet(type).orElseThrow();
            int moons = moonCount(pt, rng);
            for (int m = 0; m < moons && c.moonType().isPresent(); m++) {
                planet.moons.add(body(c, c.moonType().get().getCode(), richness, rng));
            }
            out.add(planet);
        }
        return out;
    }

    /** Lunas de un planeta: ninguna salvo que salga su probabilidad; entonces entre mín. (al menos 1) y máx. */
    static int moonCount(PlanetType type, Random rng) {
        if (type.getMoonChancePercent() <= 0 || type.getMaxMoons() <= 0 || !Picks.chance(type.getMoonChancePercent(), rng)) {
            return 0;
        }
        return Picks.between(Math.max(1, type.getMinMoons()), type.getMaxMoons(), rng);
    }

    /** Un planeta o luna de un tipo, sin lunas. */
    static Body body(PlaceCatalog c, String typeCode, Map<String, Integer> sectorRichness, Random rng) {
        PlanetType type = c.planet(typeCode).orElseThrow();
        Map<String, Double> sizes = PlaceOdds.shares(c, WeightTable.PLANET_SIZES, typeCode);
        String size = sizes.isEmpty() ? c.sizes().get(0).getCode() : Picks.pick(sizes, rng);
        Body b = new Body(typeCode, size);
        for (TraitType t : c.traits()) {
            if (Picks.chance(c.weight(WeightTable.PLANET_TRAITS, typeCode, t.getCode()), rng)) {
                b.traits.add(t.getCode());
            }
        }
        b.habitabilityPercent = habitability(c, type, b.traits);
        Map<String, Integer> richness = richness(c, sectorRichness, b.traits);
        int districts = districtCount(c, c.size(size).map(PlanetSize::getDistricts).orElse(1), b.traits);
        for (int i = 0; i < districts; i++) {
            District d = new District();
            d.kinds.addAll(DistrictRoller.roll(c, typeCode, rng));
            for (String kind : d.kinds) {
                DistrictKind k = c.district(kind).orElseThrow();
                Source s = SourcePicker.pick(c, typeCode, k, richness, rng);
                if (s != null) {
                    d.sources.add(s);
                }
            }
            b.districts.add(d);
        }
        return b;
    }

    // ---------- Rasgos ----------

    /** Habitabilidad del tipo más los puntos de sus rasgos (0..100); un tipo sin habitabilidad se queda en 0. */
    static int habitability(PlaceCatalog c, PlanetType type, List<String> traits) {
        if (type.getHabitabilityPercent() <= 0) {
            return 0;
        }
        int h = type.getHabitabilityPercent() + sum(c, traits, TraitTarget.HABITABILITY, null);
        return Math.max(0, Math.min(100, h));
    }

    /** Distritos del tamaño con el % de sus rasgos (al menos 1). */
    static int districtCount(PlaceCatalog c, int base, List<String> traits) {
        int mod = sum(c, traits, TraitTarget.DISTRICT_COUNT, null);
        return Math.max(1, (int) Math.round(base * (100 + mod) / 100.0));
    }

    /** Riqueza del sector con el % de los rasgos de cada familia (al menos 1 %). */
    static Map<String, Integer> richness(PlaceCatalog c, Map<String, Integer> sector, List<String> traits) {
        Map<String, Integer> out = new LinkedHashMap<>();
        sector.forEach((family, percent) -> {
            int mod = sum(c, traits, TraitTarget.FAMILY_RICHNESS, family);
            out.put(family, Math.max(1, (int) Math.round(percent * (100 + mod) / 100.0)));
        });
        return out;
    }

    private static int sum(PlaceCatalog c, List<String> traits, TraitTarget target, String family) {
        int total = 0;
        for (TraitType t : c.traits()) {
            if (traits.contains(t.getCode()) && t.getTarget() == target
                    && (family == null || family.equals(t.getFamily()))) {
                total += t.getModifierPercent();
            }
        }
        return total;
    }

    private static String firstSurfaceType(PlaceCatalog c) {
        return c.planets().stream().filter(p -> !p.isMoon()).findFirst().orElseThrow().getCode();
    }
}
