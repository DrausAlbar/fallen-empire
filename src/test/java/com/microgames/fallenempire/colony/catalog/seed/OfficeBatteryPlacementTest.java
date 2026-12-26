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

/** Gobierno de distrito y batería, fuera de las nubes, y lo único que queda en ellas. */
class OfficeBatteryPlacementTest {

    private static final BuildRules.Site CLOUDS = new BuildRules.Site(1, "TER07", Set.of("ZON09"), "", 5,
            Urbanizability.NONE, false);
    private static final BuildRules.Site PLAIN = new BuildRules.Site(1, "TER01", Set.of("ZON01"), "", 7);

    private final MemoryTable<ConstructionType> types = new MemoryTable<>("fe_construction_type", 1);
    private final ConstructionTypeRepository repo = types.repository(ConstructionTypeRepository.class);

    OfficeBatteryPlacementTest() {
        ConstructionCatalogBaseline.seed(repo);
        ConstructionVariantsBaseline.seed(repo,
                new MemoryTable<ConstructionModifier>("fe_construction_modifier", 1)
                        .repository(ConstructionModifierRepository.class));
    }

    private ConstructionType type(String code) {
        return repo.findByCode(code).orElseThrow();
    }

    private List<String> buildable(BuildRules.Site site) {
        return types.rows().stream().filter(t -> BuildRules.placeProblem(t, site) == null
                && BuildRules.insteadProblem(repo.findByCode(t.getInsteadOf()).orElse(null), site) == null)
                .map(ConstructionType::getCode).sorted().toList();
    }

    @Test
    void enLasNubesSoloQuedanLaCosechadoraYLosSatelites() {
        assertEquals(List.of("CON48"), buildable(CLOUDS));
        assertEquals(List.of("CON33", "CON48"), buildable(CLOUDS.withDeposit("BLD005")));
        assertEquals(List.of("CON23", "CON47"), buildable(PLAIN).stream()
                .filter(List.of("CON23", "CON47")::contains).toList(), "fuera de ellas, los dos");
    }

    private Map<String, String> shape() {
        Map<String, String> out = new TreeMap<>();
        types.rows().forEach(t -> out.put(t.getCode(), t.getDistricts() + "|" + t.getExcludedZones() + "|" + t.getNotes()));
        return out;
    }

    private void makeOld() {
        type("CON23").setExcludedZones("");
        type("CON23").setNotes("");
        type("CON47").setExcludedZones("");
        type("CON47").setNotes("Uno por distrito, menos en el orbital: los edificios de su distrito producen más.");
    }

    @Test
    void elBorradorAnteriorAcabaIgualQueUnCatalogoNuevoUnaSolaVez() {
        Map<String, String> fresh = shape();
        makeOld();
        OfficeBatteryPlacement.ensure(repo);
        DistrictOfficeLevels.ensure(repo); // las notas de ahora
        assertEquals(fresh, shape());
        type("CON23").setExcludedZones("");
        type("CON47").setExcludedZones("");
        OfficeBatteryPlacement.ensure(repo);
        assertEquals("", type("CON23").getExcludedZones(), "lo que quita después el personal no vuelve");
        assertEquals("", type("CON47").getExcludedZones());
    }
}
