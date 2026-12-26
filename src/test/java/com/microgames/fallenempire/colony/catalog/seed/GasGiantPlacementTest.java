package com.microgames.fallenempire.colony.catalog.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionModifier;
import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.rules.BuildRules;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Los edificios de las capas de nubes y el paso de un catálogo ya cargado. */
class GasGiantPlacementTest {

    private static final BuildRules.Site CLOUDS = new BuildRules.Site(1, "TER07", Set.of("ZON09"), "", 3);
    private static final BuildRules.Site RINGS = new BuildRules.Site(1, "TER06", Set.of("ZON14"), "", 3);
    private static final BuildRules.Site ORBITAL = new BuildRules.Site(0, "", Set.of(), "", 6);

    private final MemoryTable<ConstructionType> types = new MemoryTable<>("fe_construction_type", 1);
    private final ConstructionTypeRepository repo = types.repository(ConstructionTypeRepository.class);
    private final ConstructionModifierRepository mods =
            new MemoryTable<ConstructionModifier>("fe_construction_modifier", 1)
                    .repository(ConstructionModifierRepository.class);

    GasGiantPlacementTest() {
        ConstructionCatalogBaseline.seed(repo);
        ConstructionVariantsBaseline.seed(repo, mods);
    }

    private ConstructionType type(String code) {
        return repo.findByCode(code).orElseThrow();
    }

    private List<ConstructionType> storages() {
        return types.rows().stream().filter(t -> t.getKind() == ConstructionKind.STORAGE).toList();
    }

    /** Deja el catálogo como estaba antes del cambio. */
    private void makeOld() {
        repo.delete(type("CON48"));
        storages().forEach(t -> t.setExcludedZones(""));
        type("CON33").setExtractionCoproduct("RES010");
        type("CON33").setExtractionCoproductRatio(0.2);
        type("CON33").setNotes("Gasífera de las atmósferas densas: además del gas de su yacimiento saca algo de helio.");
    }

    private Map<String, String> shape() {
        Map<String, String> out = new TreeMap<>();
        types.rows().forEach(t -> out.put(t.getCode(), String.join("|", t.getName(), t.getDistricts(),
                t.getRequiredZones(), t.getExcludedZones(), t.getExtractionCoproduct(),
                "" + t.getExtractionCoproductRatio(), "" + t.getEnergy(), "" + t.getCostCredits(), t.getNotes())));
        return out;
    }

    @Test
    void enLasNubesLosSatelitesSolaresYFueraLaPlantaSolar() {
        ConstructionType satellites = type("CON48");
        ConstructionType solar = type("CON06");
        assertEquals(null, BuildRules.placeProblem(satellites, CLOUDS));
        assertEquals(BuildRules.NO_ZONE, BuildRules.placeProblem(satellites, RINGS));
        assertTrue(BuildRules.placeProblem(satellites, ORBITAL) != null, "en el orbital, la planta solar");
        assertEquals(null, BuildRules.placeProblem(solar, ORBITAL));
        assertTrue(satellites.isSolar(), "también dependen de la estrella");
        assertTrue(satellites.getEnergy() < solar.getEnergy(), "menos eficientes");
        assertTrue(satellites.getCostCredits() > solar.getCostCredits(), "más costosos");
        assertEquals(solar.getJobs(), satellites.getJobs());
    }

    @Test
    void ningunAlmacenVaEnLasNubesPeroSiEnElOrbitalYEnLosAnillos() {
        assertEquals(13, storages().size());
        for (ConstructionType t : storages()) {
            assertEquals(BuildRules.EXCLUDED_ZONE, BuildRules.placeProblem(t, CLOUDS), t.getCode());
            assertEquals(null, BuildRules.placeProblem(t, ORBITAL), t.getCode());
            assertEquals(null, BuildRules.placeProblem(t, RINGS), t.getCode());
        }
    }

    @Test
    void laCosechadoraSoloSacaSuYacimiento() {
        assertTrue(type("CON33").isExtraction());
        assertEquals("", type("CON33").getExtractionCoproduct());
    }

    @Test
    void elBorradorAnteriorAcabaIgualQueUnCatalogoNuevoYRepetirloNoCambiaNada() {
        Map<String, String> fresh = shape();
        makeOld();
        GasGiantPlacement.ensure(repo);
        assertEquals(fresh, shape());
        GasGiantPlacement.ensure(repo);
        EnergyWaterPlacement.ensure(repo, mods);
        assertEquals(fresh, shape(), "los satélites no se toman por la planta eléctrica antigua");
    }

    @Test
    void loQueCambieDespuesElPersonalNoSeDeshaceAlArrancar() {
        makeOld();
        GasGiantPlacement.ensure(repo);
        type("CON03").setExcludedZones("");
        repo.delete(type("CON48"));
        GasGiantPlacement.ensure(repo);
        assertEquals("", type("CON03").getExcludedZones());
        assertFalse(repo.findByCode("CON48").isPresent());
    }

    @Test
    void unaCosechadoraConOtroCoproductoSeRespeta() {
        makeOld();
        type("CON33").setExtractionCoproduct("RES008");
        GasGiantPlacement.ensure(repo);
        assertEquals("RES008", type("CON33").getExtractionCoproduct());
    }
}
