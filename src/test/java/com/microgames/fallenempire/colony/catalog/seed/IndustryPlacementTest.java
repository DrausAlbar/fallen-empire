package com.microgames.fallenempire.colony.catalog.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.catalog.ConstructionModifier;
import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.rules.BuildRules;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Dónde va la industria pesada y la ligera, y el paso de un catálogo ya cargado. */
class IndustryPlacementTest {

    private static final List<String> HEAVY = List.of("CON11", "CON12", "CON13", "CON14", "CON16", "CON18", "CON19",
            "CON20");
    private static final List<String> LIGHT = List.of("CON15", "CON17", "CON21");
    private static final BuildRules.Site CLOUDS = new BuildRules.Site(1, "TER07", Set.of("ZON09"), "", 5);
    private static final BuildRules.Site RINGS = new BuildRules.Site(1, "TER06", Set.of("ZON14"), "", 3);
    private static final BuildRules.Site MOUNTAIN = new BuildRules.Site(1, "TER03", Set.of("ZON01"), "", 3);
    private static final BuildRules.Site ORBITAL = new BuildRules.Site(0, "", Set.of(), "", 8);

    private final MemoryTable<ConstructionType> types = new MemoryTable<>("fe_construction_type", 1);
    private final ConstructionTypeRepository repo = types.repository(ConstructionTypeRepository.class);

    IndustryPlacementTest() {
        ConstructionCatalogBaseline.seed(repo);
        ConstructionVariantsBaseline.seed(repo,
                new MemoryTable<ConstructionModifier>("fe_construction_modifier", 1)
                        .repository(ConstructionModifierRepository.class));
    }

    private ConstructionType type(String code) {
        return repo.findByCode(code).orElseThrow();
    }

    @Test
    void laPesadaSoloEnDistritosNaturalesYNingunaEnLasNubes() {
        for (String code : HEAVY) {
            assertNotNull(BuildRules.placeProblem(type(code), CLOUDS), code);
            assertNotNull(BuildRules.placeProblem(type(code), ORBITAL), code);
            assertNull(BuildRules.placeProblem(type(code), RINGS), code);
        }
        for (String code : LIGHT) {
            assertEquals(BuildRules.EXCLUDED_ZONE, BuildRules.placeProblem(type(code), CLOUDS), code);
            assertNull(BuildRules.placeProblem(type(code), ORBITAL), code);
            assertNull(BuildRules.placeProblem(type(code), MOUNTAIN), code);
        }
    }

    private void makeOld() {
        String heavy = "TER01,TER04,TER05,TER06,TER07,TER11,TER14";
        HEAVY.forEach(c -> type(c).setDistricts(heavy));
        List.of("CON18", "CON19", "CON20").forEach(c -> type(c).setDistricts(heavy + ",ORB"));
        LIGHT.forEach(c -> {
            type(c).setDistricts("*");
            type(c).setExcludedZones("");
        });
    }

    private Map<String, String> shape() {
        Map<String, String> out = new TreeMap<>();
        types.rows().forEach(t -> out.put(t.getCode(), t.getDistricts() + "|" + t.getExcludedZones()));
        return out;
    }

    @Test
    void elBorradorAnteriorAcabaIgualQueUnCatalogoNuevoUnaSolaVez() {
        Map<String, String> fresh = shape();
        makeOld();
        IndustryPlacement.ensure(repo);
        assertEquals(fresh, shape());
        type("CON11").setDistricts("TER01,TER04,TER05,TER06,TER07,TER11,TER14");
        type("CON15").setDistricts("*");
        IndustryPlacement.ensure(repo);
        assertEquals("TER01,TER04,TER05,TER06,TER07,TER11,TER14", type("CON11").getDistricts(),
                "lo que cambia después el personal se queda");
        assertEquals("*", type("CON15").getDistricts());
    }

    @Test
    void unaIndustriaCambiadaPorElPersonalSeRespeta() {
        makeOld();
        type("CON11").setDistricts("TER01,TER07");
        IndustryPlacement.ensure(repo);
        assertEquals("TER01,TER07", type("CON11").getDistricts());
        assertEquals(ConstructionCatalogBaseline.HEAVY, type("CON12").getDistricts());
    }
}
