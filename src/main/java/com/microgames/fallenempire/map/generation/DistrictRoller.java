package com.microgames.fallenempire.map.generation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.DistrictRules;
import com.microgames.fallenempire.map.catalog.DistrictZone;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.TraitTarget;
import com.microgames.fallenempire.map.generation.Work.Body;
import com.microgames.fallenempire.map.generation.Work.District;

/**
 * Los distritos naturales de un cuerpo (docs/diseno-distritos.md), con las partes de {@link DistrictRules}. Cada uno, en
 * este orden y siempre con el mismo azar: su clima (el del tipo de planeta según sea habitable o no, su órbita y su
 * estrella), su terreno (el del clima y el planeta; algunos traen su propio clima), sus características (la fija del
 * terreno y cada una con su probabilidad, hasta {@link DistrictRules#MAX_FEATURES}) y sus yacimientos ({@link Deposits}).
 * Los planetas grandes tienen polos: si ninguno salió con un clima polar, lo toma el último.
 */
final class DistrictRoller {

    private DistrictRoller() {
    }

    /** Los distritos de un cuerpo ya con tipo, tamaño, zona orbital, rasgos y si es habitable, en un sistema de esa estrella. */
    static List<District> roll(PlaceCatalog c, Body body, int count, String star, Map<String, Integer> richness,
                               Random rng) {
        List<String> climates = climates(c, body, count, star, rng);
        List<District> out = new ArrayList<>();
        for (String climate : climates) {
            out.add(district(c, body, climate, star, richness, rng));
        }
        return out;
    }

    /** El clima de cada distrito (vacío si el planeta no tiene pesos de clima), con al menos un polo si le toca. */
    static List<String> climates(PlaceCatalog c, Body body, int count, String star, Random rng) {
        Map<String, Double> shares = DistrictRules.climates(c, body.typeCode, body.habitable, orbit(body), star);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            out.add(shares.isEmpty() ? "" : Picks.pick(shares, rng));
        }
        DistrictRules.polarClimate(c, body.typeCode, body.habitable, count).filter(polar -> !out.contains(polar))
                .ifPresent(polar -> out.set(count - 1, polar));
        return out;
    }

    private static District district(PlaceCatalog c, Body body, String climate, String star,
                                     Map<String, Integer> richness, Random rng) {
        District d = new District();
        d.kindCode = Picks.pick(DistrictRules.terrains(c, body.typeCode, climate), rng);
        ground(c, d, climate);
        features(c, body, star, d, rng);
        d.slots = DistrictRules.slots(c, d.kindCode, d.zones);
        Deposits.roll(c, body, d, richness, rng);
        return d;
    }

    /** Lo que trae siempre el terreno de un distrito: su clima (el fijo o el que le salió) y su característica fija. */
    static void ground(PlaceCatalog c, District d, String climate) {
        DistrictKind terrain = c.district(d.kindCode).orElseThrow();
        String own = DistrictRules.climateOf(terrain, climate);
        if (!own.isEmpty()) {
            d.zones.add(own);
        }
        if (!terrain.getFixedFeature().isEmpty()) {
            d.zones.add(terrain.getFixedFeature());
        }
    }

    /** Cada característica con su probabilidad (por los rasgos del planeta), mientras quepa en el terreno y en el máximo. */
    private static void features(PlaceCatalog c, Body body, String star, District d, Random rng) {
        int chosen = c.district(d.kindCode).orElseThrow().getFixedFeature().isEmpty() ? 0 : 1;
        for (DistrictZone z : c.zones(false)) {
            double p = DistrictRules.zoneChance(c, z.getCode(), body.typeCode, orbit(body), star)
                    * (100 + BodyGenerator.sum(c, body.traits, TraitTarget.ZONE_CHANCE, z.getCode())) / 100.0;
            if (p > 0 && Picks.chance(p * 100, rng) && chosen < DistrictRules.MAX_FEATURES
                    && !d.zones.contains(z.getCode()) && DistrictRules.fits(c, z.getCode(), d.kindCode, d.zones)) {
                d.zones.add(z.getCode());
                chosen++;
            }
        }
    }

    static String orbit(Body body) {
        return body.orbitBand.isEmpty() ? null : body.orbitBand;
    }
}
