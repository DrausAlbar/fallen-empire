package com.microgames.fallenempire.map;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Pasa los distritos de los mapas ya generados con los tipos Habitable, Minero y Yermo (DISnn) al modelo de climas y
 * terrenos (docs/diseno-distritos.md): el terreno más parecido, el clima fijo de cinturones y gaseosos, y los
 * yacimientos agrícolas como Suelo fértil (la granja ya no los necesita). Conservan sus cupos, sus edificios y los demás
 * yacimientos. Cada distrito, una sola vez.
 */
@Configuration
public class DistrictTerrainRedesign {

    static final String OLD_PREFIX = "DIS";
    static final String OLD_HABITABLE = "DIS01";
    static final String OLD_MINING = "DIS03";
    static final String OLD_MICROGRAVITY = "ZON10";
    static final Set<String> OLD_FARM_DEPOSITS = Set.of("RES013", "RES014", "RES015");

    static final String PLAIN = "TER01";
    static final String HILLS = "TER02";
    static final String MOUNTAIN = "TER03";
    static final String BASIN = "TER04";
    static final String ASTEROIDS = "TER06";
    static final String CLOUDS = "TER07";
    static final String COAST = "ZON04";
    static final String DENSE_ATMOSPHERE = "ZON09";
    static final String FERTILE_SOIL = "ZON12";
    static final String NO_ATMOSPHERE = "ZON14";
    /** Cupos desde los que un distrito habitable pasa a ser una llanura; con menos, unas colinas. */
    static final int PLAIN_SLOTS = 5;

    @Bean
    CommandLineRunner redesignDistricts(PlanetDistrictRepository districts, DistrictSourceRepository sources) {
        return args -> ensure(districts, sources);
    }

    static void ensure(PlanetDistrictRepository districts, DistrictSourceRepository sources) {
        for (PlanetDistrict d : districts.findByKindCodeStartingWithOrderById(OLD_PREFIX)) {
            List<DistrictSource> own = sources.findByDistrictIdOrderBySlotAscIdAsc(d.getId());
            List<DistrictSource> farm = own.stream().filter(s -> OLD_FARM_DEPOSITS.contains(s.getResourceCode()))
                    .toList();
            String terrain = terrain(d);
            for (DistrictSource s : own) {
                if (!farm.contains(s)) {
                    s.setKindCode(terrain);
                    sources.save(s);
                }
            }
            sources.deleteAll(farm);
            d.redesign(terrain, zones(d, !farm.isEmpty()));
            districts.save(d);
        }
    }

    static String terrain(PlanetDistrict d) {
        List<String> zones = d.zoneCodes();
        if (zones.contains(OLD_MICROGRAVITY)) {
            return ASTEROIDS;
        }
        if (zones.contains(DENSE_ATMOSPHERE)) {
            return CLOUDS;
        }
        if (zones.contains(COAST)) {
            return BASIN;
        }
        return switch (d.getKindCode()) {
            case OLD_HABITABLE -> d.getSlots() >= PLAIN_SLOTS ? PLAIN : HILLS;
            case OLD_MINING -> MOUNTAIN;
            default -> PLAIN;
        };
    }

    /** El clima primero: los cinturones pasan de Microgravedad a Sin atmósfera; con granja, Suelo fértil. */
    static List<String> zones(PlanetDistrict d, boolean fertile) {
        List<String> out = new ArrayList<>();
        List<String> old = d.zoneCodes();
        if (old.contains(OLD_MICROGRAVITY)) {
            out.add(NO_ATMOSPHERE);
        } else if (old.contains(DENSE_ATMOSPHERE)) {
            out.add(DENSE_ATMOSPHERE);
        }
        old.stream().filter(z -> !z.equals(OLD_MICROGRAVITY) && !out.contains(z)).forEach(out::add);
        if (fertile && !out.contains(FERTILE_SOIL)) {
            out.add(FERTILE_SOIL);
        }
        return out;
    }
}
