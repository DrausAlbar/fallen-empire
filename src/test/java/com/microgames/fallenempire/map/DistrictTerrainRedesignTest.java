package com.microgames.fallenempire.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.testsupport.MemoryTable;

/** Los distritos de un mapa ya generado pasan al modelo de climas y terrenos sin perder cupos ni yacimientos. */
class DistrictTerrainRedesignTest {

    private final MemoryTable<PlanetDistrict> districts = new MemoryTable<>("fe_planet_district", 1);
    private final MemoryTable<DistrictSource> sources = new MemoryTable<>("fe_district_source", 1);
    private final PlanetDistrictRepository repo = districts.repository(PlanetDistrictRepository.class);
    private final DistrictSourceRepository sourceRepo = sources.repository(DistrictSourceRepository.class);

    private PlanetDistrict district(String kind, int slots, String zones, String... resource) {
        PlanetDistrict d = repo.save(new PlanetDistrict(null, districts.rows().size() + 1, kind, slots, zones));
        for (String r : resource) {
            sourceRepo.save(new DistrictSource(d, 0, kind, r, "RIQ3", 100));
        }
        return d;
    }

    @Test
    void cadaDistritoTomaElTerrenoMasParecido() {
        PlanetDistrict big = district("DIS01", 7, "ZON01");
        PlanetDistrict small = district("DIS01", 3, "ZON02");
        PlanetDistrict mine = district("DIS03", 3, "ZON02", "RES002");
        PlanetDistrict coast = district("DIS03", 5, "ZON01,ZON04", "RES000");
        PlanetDistrict belt = district("DIS03", 3, "ZON10", "RES003");
        PlanetDistrict gas = district("DIS03", 5, "ZON09", "RES008");
        DistrictTerrainRedesign.ensure(repo, sourceRepo);
        assertEquals("TER01 [ZON01]", shape(big));
        assertEquals("TER02 [ZON02]", shape(small));
        assertEquals("TER03 [ZON02]", shape(mine));
        assertEquals("TER04 [ZON01, ZON04]", shape(coast));
        assertEquals("TER06 [ZON14]", shape(belt), "el cinturón no tiene atmósfera");
        assertEquals("TER07 [ZON09]", shape(gas));
        assertEquals(7, big.getSlots(), "conserva sus cupos");
        assertEquals(List.of("TER03", "TER04", "TER06", "TER07"), sources.rows().stream()
                .map(DistrictSource::getKindCode).toList());
    }

    @Test
    void elYacimientoAgricolaPasaASueloFertilUnaSolaVez() {
        PlanetDistrict farm = district("DIS01", 5, "ZON01", "RES013");
        DistrictTerrainRedesign.ensure(repo, sourceRepo);
        assertEquals("TER01 [ZON01, ZON12]", shape(farm));
        assertTrue(sources.rows().isEmpty());
        DistrictTerrainRedesign.ensure(repo, sourceRepo);
        assertEquals("TER01 [ZON01, ZON12]", shape(farm));
    }

    private static String shape(PlanetDistrict d) {
        return d.getKindCode() + " " + d.zoneCodes();
    }
}
