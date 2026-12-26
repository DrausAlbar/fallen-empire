package com.microgames.fallenempire.colony.catalog.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
import com.microgames.fallenempire.map.catalog.Urbanizability;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Dónde va cada granja y el paso de un catálogo ya cargado. */
class CultivationPlacementTest {

    private static final Set<String> HABITABLE = Set.of("ZON01", "ZON15", "ZON02", "ZON03");

    private final MemoryTable<ConstructionType> types = new MemoryTable<>("fe_construction_type", 1);
    private final ConstructionTypeRepository repo = types.repository(ConstructionTypeRepository.class);

    CultivationPlacementTest() {
        ConstructionCatalogBaseline.seed(repo);
        ConstructionVariantsBaseline.seed(repo,
                new MemoryTable<ConstructionModifier>("fe_construction_modifier", 1)
                        .repository(ConstructionModifierRepository.class));
    }

    private ConstructionType type(String code) {
        return repo.findByCode(code).orElseThrow();
    }

    private static BuildRules.Site site(String terrain, String... zones) {
        return new BuildRules.Site(1, terrain, Set.of(zones), "", 5, Urbanizability.HIGH, HABITABLE.contains(zones[0]));
    }

    /** Qué granja va: "granja", "hidropónica", "las dos" o "ninguna". */
    private String farmAt(BuildRules.Site site) {
        boolean farm = BuildRules.placeProblem(type("CON10"), site) == null;
        boolean hydroponic = BuildRules.placeProblem(type("CON28"), site) == null
                && BuildRules.insteadProblem(type(type("CON28").getInsteadOf()), site) == null;
        return farm ? hydroponic ? "las dos" : "granja" : hydroponic ? "hidropónica" : "ninguna";
    }

    @Test
    void laHidroponicaVaDondeNoCabeLaGranjaMenosEnLasNubes() {
        for (String terrain : List.of("TER01", "TER02", "TER04", "TER08", "TER09", "TER10")) {
            assertEquals("granja", farmAt(site(terrain, "ZON15")), terrain);
        }
        assertEquals("hidropónica", farmAt(site("TER03", "ZON01")), "montaña");
        assertEquals("hidropónica", farmAt(site("TER01", "ZON03")), "clima helado");
        assertEquals("hidropónica", farmAt(site("TER10", "ZON17")), "pantano tóxico");
        assertEquals("hidropónica", farmAt(site("TER01", "ZON01", "ZON07")), "irradiado");
        assertEquals("hidropónica", farmAt(site("TER06", "ZON14")), "asteroides y anillos");
        assertEquals("ninguna", farmAt(site("TER07", "ZON09")), "capas de nubes");
        assertEquals("hidropónica", farmAt(new BuildRules.Site(0, "", Set.of(), "", 8)), "orbital");
    }

    private void makeOld() {
        type("CON10").setDistricts("TER01,TER02,TER04,TER08");
        type("CON28").setInsteadOf("");
        type("CON28").setExcludedZones("");
        type("CON28").setNotes("Vegetal con agua y energía, en cualquier distrito y en el orbital: la comida de los planetas "
                + "no habitables.");
    }

    private Map<String, String> shape() {
        Map<String, String> out = new TreeMap<>();
        types.rows().forEach(t -> out.put(t.getCode(), String.join("|", t.getDistricts(), t.getExcludedZones(),
                t.getInsteadOf(), t.getNotes())));
        return out;
    }

    @Test
    void elBorradorAnteriorAcabaIgualQueUnCatalogoNuevoUnaSolaVez() {
        Map<String, String> fresh = shape();
        makeOld();
        CultivationPlacement.ensure(repo);
        assertEquals(fresh, shape());
        type("CON28").setInsteadOf("");
        type("CON10").setDistricts("TER01,TER02,TER04,TER08");
        CultivationPlacement.ensure(repo);
        assertEquals("", type("CON28").getInsteadOf(), "lo que quita después el personal no vuelve");
        assertEquals("TER01,TER02,TER04,TER08", type("CON10").getDistricts());
    }

    @Test
    void unaGranjaCambiadaPorElPersonalSeRespeta() {
        makeOld();
        type("CON10").setDistricts("TER01");
        CultivationPlacement.ensure(repo);
        assertEquals("TER01", type("CON10").getDistricts());
        assertEquals("hidropónica", farmAt(site("TER02", "ZON01")), "y la hidropónica la sigue");
    }
}
