package com.microgames.fallenempire.map.generation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.microgames.fallenempire.map.catalog.DistrictRules;
import com.microgames.fallenempire.map.catalog.OrbitBand;
import com.microgames.fallenempire.map.catalog.OrbitZones;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.PlaceOdds;
import com.microgames.fallenempire.map.catalog.PlanetSize;
import com.microgames.fallenempire.map.catalog.PlanetType;
import com.microgames.fallenempire.map.catalog.StarType;
import com.microgames.fallenempire.map.catalog.TraitTarget;
import com.microgames.fallenempire.map.catalog.TraitType;
import com.microgames.fallenempire.map.catalog.WeightTable;
import com.microgames.fallenempire.map.generation.Work.Body;

/**
 * Planetas y lunas de un sistema: cuántos (de su estrella; al menos uno, para que el sistema pueda tener todos los
 * recursos), la zona orbital de cada órbita (según la franja habitable de la estrella), su tipo (pesos de la estrella
 * por el factor de la zona orbital), su tamaño, sus rasgos (cada uno con su %), si es habitable (tipo, órbita
 * y rasgos), sus distritos ({@link DistrictRoller}) y sus lunas (en la zona orbital de
 * su planeta). Los rasgos se aplican al generar: probabilidad de ser habitable (puntos), número de distritos (%) y riqueza de una
 * familia (%) y probabilidad de una característica (%); los de energía los leerá la economía.
 */
final class BodyGenerator {

    static final int MIN_PLANETS = 1;

    private BodyGenerator() {
    }

    static List<Body> planets(PlaceCatalog c, StarType star, Map<String, Integer> richness, Random rng) {
        int count = Math.max(MIN_PLANETS, Picks.between(star.getMinPlanets(), star.getMaxPlanets(), rng));
        List<Body> out = new ArrayList<>();
        for (int orbit = 1; orbit <= count; orbit++) {
            String band = OrbitZones.band(c, star, orbit, count).map(OrbitBand::getCode).orElse("");
            Map<String, Double> types = PlaceOdds.planetsAt(c, star.getCode(), band.isEmpty() ? null : band);
            String type = types.isEmpty() ? firstSurfaceType(c) : Picks.pick(types, rng);
            Body planet = body(c, type, band, star.getCode(), richness, rng);
            PlanetType pt = c.planet(type).orElseThrow();
            int moons = moonCount(pt, rng);
            for (int m = 0; m < moons && c.moonType().isPresent(); m++) {
                planet.moons.add(body(c, c.moonType().get().getCode(), band, star.getCode(), richness, rng));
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

    /** Un planeta o luna de un tipo, en una zona orbital (vacía = ninguna) de una estrella, sin lunas. */
    static Body body(PlaceCatalog c, String typeCode, String band, String star, Map<String, Integer> sectorRichness,
                     Random rng) {
        PlanetType type = c.planet(typeCode).orElseThrow();
        Map<String, Double> sizes = PlaceOdds.shares(c, WeightTable.PLANET_SIZES, typeCode);
        String size = sizes.isEmpty() ? c.sizes().get(0).getCode() : Picks.pick(sizes, rng);
        PlanetSize planetSize = c.size(size).orElseThrow();
        Body b = new Body(typeCode, size);
        b.orbitBand = band;
        for (TraitType t : c.traits()) {
            if (Picks.chance(c.weight(WeightTable.PLANET_TRAITS, typeCode, t.getCode()), rng)) {
                b.traits.add(t.getCode());
            }
        }
        b.habitable = Picks.chance(DistrictRules.habitableChance(type, c.orbit(band).orElse(null),
                points(c, b.traits, TraitTarget.HABITABILITY)) * 100, rng);
        Map<String, Integer> richness = richness(c, sectorRichness, b.traits);
        int districts = DistrictRules.districtCount(planetSize, type,
                sum(c, b.traits, TraitTarget.DISTRICT_COUNT, null));
        b.districts.addAll(DistrictRoller.roll(c, b, districts, star, richness, rng));
        return b;
    }

    // ---------- Rasgos ----------

    /** Riqueza del sector con el % de los rasgos de cada familia (al menos 1 %). */
    static Map<String, Integer> richness(PlaceCatalog c, Map<String, Integer> sector, List<String> traits) {
        Map<String, Integer> out = new LinkedHashMap<>();
        sector.forEach((family, percent) -> {
            int mod = sum(c, traits, TraitTarget.FAMILY_RICHNESS, family);
            out.put(family, Math.max(1, (int) Math.round(percent * (100 + mod) / 100.0)));
        });
        return out;
    }

    /** Suma de los rasgos de un efecto; {@code on}: la familia o la característica a la que afecta (null = da igual). */
    static int sum(PlaceCatalog c, List<String> traits, TraitTarget target, String on) {
        int total = 0;
        for (TraitType t : c.traits()) {
            if (traits.contains(t.getCode()) && t.getTarget() == target
                    && (on == null || on.equals(target == TraitTarget.ZONE_CHANCE ? t.getZone() : t.getFamily()))) {
                total += t.getModifierPercent();
            }
        }
        return total;
    }

    /** Lo que suma cada rasgo de un efecto, por separado. */
    private static List<Integer> points(PlaceCatalog c, List<String> traits, TraitTarget target) {
        return c.traits().stream().filter(t -> traits.contains(t.getCode()) && t.getTarget() == target)
                .map(TraitType::getModifierPercent).toList();
    }

    private static String firstSurfaceType(PlaceCatalog c) {
        return c.planets().stream().filter(p -> !p.isMoon()).findFirst().orElseThrow().getCode();
    }
}
