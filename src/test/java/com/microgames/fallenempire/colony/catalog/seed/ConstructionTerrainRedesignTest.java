package com.microgames.fallenempire.colony.catalog.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.catalog.ConstructionModifier;
import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** El paso de un catálogo de construcciones ya cargado (Habitable, Minero, Yermo) a climas, terrenos y urbanizabilidad. */
class ConstructionTerrainRedesignTest {

    /** Distritos de cada construcción en el borrador anterior. */
    private static final Map<String, String> OLD = Map.ofEntries(Map.entry("CON01", "DIS01,ORB"),
            Map.entry("CON03", "DIS04,DIS01,ORB"), Map.entry("CON04", "DIS01,ORB"), Map.entry("CON05", "DIS03,DIS01"),
            Map.entry("CON06", "DIS04,DIS01"), Map.entry("CON07", "DIS03"), Map.entry("CON08", "DIS03"),
            Map.entry("CON09", "DIS03"), Map.entry("CON10", "DIS01"), Map.entry("CON11", "DIS04,DIS01"),
            Map.entry("CON12", "DIS04,DIS01"), Map.entry("CON13", "DIS04,DIS01"), Map.entry("CON14", "DIS04,DIS01"),
            Map.entry("CON15", "DIS01,DIS04"), Map.entry("CON16", "DIS04,DIS01"), Map.entry("CON17", "DIS04,DIS01"),
            Map.entry("CON18", "DIS04,DIS01,ORB"), Map.entry("CON19", "DIS04,DIS01,ORB"),
            Map.entry("CON20", "DIS04,ORB"), Map.entry("CON21", "DIS01,DIS04"), Map.entry("CON23", "DIS04,DIS01"),
            Map.entry("CON28", "ORB"), Map.entry("CON29", "DIS01,DIS04"), Map.entry("CON30", "DIS03,DIS01"),
            Map.entry("CON31", "DIS03,DIS01"), Map.entry("CON32", "DIS01,DIS03,DIS04"), Map.entry("CON33", "DIS03"));

    private final MemoryTable<ConstructionType> types = new MemoryTable<>("fe_construction_type", 1);
    private final MemoryTable<ConstructionModifier> modifiers = new MemoryTable<>("fe_construction_modifier", 1);
    private final ConstructionTypeRepository repo = types.repository(ConstructionTypeRepository.class);
    private final ConstructionModifierRepository mods = modifiers.repository(ConstructionModifierRepository.class);

    /** Un catálogo como el que dejaba el borrador anterior. */
    ConstructionTerrainRedesignTest() {
        seed();
        List.copyOf(modifiers.rows()).forEach(mods::delete);
        OLD.forEach((code, districts) -> type(code).setDistricts(districts));
        type("CON02").setRequiredZones("ZON01,ZON02,ZON03");
        type("CON05").setExcludedZones("ZON03");
        type("CON30").setRequiredZones("ZON03");
        type("CON32").setRequiredZones("ZON05");
        type("CON31").setAmbientResource("");
        type("CON09").setExcludedZones("");
        type("CON31").setEnergy(-2);
        modifier("CON31", "ZON04", ModifierEffect.PRODUCTION, 20);
        modifier("CON06", "ZON02", ModifierEffect.ENERGY, 20);
        modifier("CON06", "ZON06", ModifierEffect.ENERGY, 50);
        ConstructionType farm = type("CON10");
        farm.setExtraction(true);
        farm.setOpenAir(false);
        farm.setRequiredZones("");
        farm.setNotes("");
        farm.setName("Granja / biofábrica");
        modifier("CON01", "ZON02", ModifierEffect.HOUSING, -30);
        modifier("CON01", "ZON03", ModifierEffect.HOUSING, -30);
        modifier("CON01", "ZON07", ModifierEffect.HOUSING, -50);
        modifier("CON07", "ZON10", ModifierEffect.PRODUCTION, 20);
        modifier("CON08", "ZON10", ModifierEffect.PRODUCTION, 20);
        modifier("CON10", "ZON02", ModifierEffect.PRODUCTION, -30);
        modifier("CON10", "ZON03", ModifierEffect.PRODUCTION, -30);
        modifier("CON30", "ZON03", ModifierEffect.PRODUCTION, 50);
    }

    private void seed() {
        ConstructionCatalogBaseline.seed(repo);
        ConstructionVariantsBaseline.seed(repo, mods);
        ConstructionTerrainRedesign.ensure(repo, mods);
        ConstructionClimateRedesign.ensure(repo);
        EnergyWaterPlacement.ensure(repo, mods);
        ExtractorPlacement.ensure(repo, mods);
        IndustryPlacement.ensure(repo);
        OfficeBatteryPlacement.ensure(repo);
        PlaceBonuses.ensure(repo, mods);
    }

    private ConstructionType type(String code) {
        return repo.findByCode(code).orElseThrow();
    }

    private void modifier(String code, String zone, ModifierEffect effect, int percent) {
        mods.save(new ConstructionModifier(code, zone, effect, percent));
    }

    /** Lo que decide dónde va y cómo rinde cada construcción, por código. */
    private static Map<String, String> shape(MemoryTable<ConstructionType> types,
                                             MemoryTable<ConstructionModifier> modifiers) {
        Map<String, String> out = new TreeMap<>();
        types.rows().forEach(t -> out.put(t.getCode(), t.getName() + "|" + t.getDistricts() + "|" + t.getRequiredZones()
                + "|" + t.getExcludedZones() + "|" + t.isExtraction() + "|" + t.isOpenAir() + "|" + t.getAmbientResource() + "|" + t.getEnergy() + "|" + t.getJobs() + "|"
                + t.getNotes()));
        modifiers.rows().stream().map(m -> m.getConstructionCode() + " " + m.getZoneCode() + " " + m.getEffect() + " "
                + m.getPercent()).forEach(m -> out.put(m, ""));
        return out;
    }

    @Test
    void elBorradorAnteriorAcabaIgualQueUnCatalogoNuevo() {
        seed();
        MemoryTable<ConstructionType> freshTypes = new MemoryTable<>("fe_construction_type", 1);
        MemoryTable<ConstructionModifier> freshModifiers = new MemoryTable<>("fe_construction_modifier", 1);
        ConstructionCatalogBaseline.seed(freshTypes.repository(ConstructionTypeRepository.class));
        ConstructionVariantsBaseline.seed(freshTypes.repository(ConstructionTypeRepository.class),
                freshModifiers.repository(ConstructionModifierRepository.class));
        assertEquals(shape(freshTypes, freshModifiers), shape(types, modifiers));
    }

    @Test
    void respetaLoQueCambioElPersonal() {
        type("CON11").setDistricts("DIS03,ORB");
        type("CON02").setRequiredZones("ZON01");
        type("CON10").setName("Finca");
        mods.findByConstructionCode("CON01").stream().filter(m -> m.getZoneCode().equals("ZON02")).findFirst()
                .orElseThrow().setPercent(-10);
        seed();
        assertEquals("*,ORB", type("CON11").getDistricts());
        assertEquals("ZON01", type("CON02").getRequiredZones());
        assertEquals("Finca", type("CON10").getName());
        assertEquals(List.of(-10), mods.findByConstructionCode("CON01").stream().map(ConstructionModifier::getPercent)
                .toList(), "solo se quitan los del borrador");
    }

    @Test
    void sePasaUnaSolaVez() {
        seed();
        assertTrue(types.rows().stream().noneMatch(t -> t.getDistricts().contains("DIS")));
        type("CON05").setExcludedZones("ZON03");
        type("CON28").setDistricts("ORB");
        seed();
        assertEquals("ZON03", type("CON05").getExcludedZones());
        assertEquals("ORB", type("CON28").getDistricts());
        assertFalse(type("CON10").isExtraction());
    }
}
