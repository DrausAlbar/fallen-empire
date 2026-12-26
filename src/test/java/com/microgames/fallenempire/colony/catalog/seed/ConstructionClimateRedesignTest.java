package com.microgames.fallenempire.colony.catalog.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionModifier;
import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Un catálogo de construcciones del borrador anterior pasa a los climas y terrenos nuevos sin pisar lo editado. */
class ConstructionClimateRedesignTest {

    private static final String HEAVY = "TER01,TER04,TER05,TER06,TER07";

    private final MemoryTable<ConstructionType> types = new MemoryTable<>("fe_construction_type", 1);
    private final MemoryTable<ConstructionModifier> modifiers = new MemoryTable<>("fe_construction_modifier", 1);
    private final ConstructionTypeRepository repo = types.repository(ConstructionTypeRepository.class);
    private final ConstructionModifierRepository mods = modifiers.repository(ConstructionModifierRepository.class);
    private final Map<String, String> fresh;

    /** Un catálogo como el que hay cargado antes del cambio. */
    ConstructionClimateRedesignTest() {
        ConstructionCatalogBaseline.seed(repo);
        ConstructionVariantsBaseline.seed(repo, mods);
        fresh = shape();
        for (String code : List.of("CON11", "CON12", "CON13", "CON14", "CON16")) {
            type(code).setDistricts(HEAVY);
        }
        for (String code : List.of("CON18", "CON19", "CON20")) {
            type(code).setDistricts(HEAVY + ",ORB");
        }
        type("CON10").setDistricts("TER01,TER02,TER04");
        type("CON10").setRequiredZones("ZON01,ZON02");
        type("CON10").setNotes("Vegetal, ganado y productos agrícolas al aire libre: solo en planetas habitables y con "
                + "clima templado o árido.");
        type("CON05").setExcludedZones("ZON03,ZON14");
        type("CON30").setRequiredZones("ZON03,ZON14");
        type("CON29").setRequiredZones("ZON01");
        type("CON29").setNotes("Separa el aire en nitrógeno y oxígeno: solo en clima templado (atmósfera respirable).");
        repo.delete(type(ConstructionCatalogBaseline.DISTRICT_OFFICE_CODE));
    }

    private ConstructionType type(String code) {
        return repo.findByCode(code).orElseThrow();
    }

    private void start() {
        ConstructionCatalogBaseline.seed(repo);
        ConstructionVariantsBaseline.seed(repo, mods);
        ConstructionClimateRedesign.ensure(repo);
    }

    private Map<String, String> shape() {
        Map<String, String> out = new TreeMap<>();
        types.rows().forEach(t -> out.put(t.getCode(), t.getName() + "|" + t.getDistricts() + "|" + t.getRequiredZones()
                + "|" + t.getExcludedZones() + "|" + t.getDistrictProductionPercent() + "|" + t.getNotes()));
        modifiers.rows().forEach(m -> out.put(m.getConstructionCode() + " " + m.getZoneCode() + " " + m.getEffect() + " "
                + m.getPercent(), ""));
        return out;
    }

    @Test
    void elBorradorAnteriorAcabaIgualQueUnCatalogoNuevoYRepetirloNoCambiaNada() {
        start();
        assertEquals(fresh, shape());
        start();
        assertEquals(fresh, shape());
    }

    @Test
    void respetaLoQueCambioElPersonal() {
        type("CON11").setDistricts("TER01");
        type("CON10").setRequiredZones("ZON01");
        type("CON05").setExcludedZones("ZON03");
        start();
        assertEquals("TER01", type("CON11").getDistricts());
        assertEquals("ZON01", type("CON10").getRequiredZones());
        assertEquals("ZON03", type("CON05").getExcludedZones());
    }

    @Test
    void elGobiernoDeDistritoEsUnoDeTresNivelesFueraDelOrbital() {
        start();
        ConstructionType office = type(ConstructionCatalogBaseline.DISTRICT_OFFICE_CODE);
        assertEquals(ConstructionKind.DISTRICT_OFFICE, office.getKind());
        assertEquals("*", office.getDistricts());
        assertEquals(3, office.getMaxLevel());
        assertEquals(20, office.getDistrictProductionPercent());
    }
}
