package com.microgames.fallenempire.colony.catalog.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** El borrador del catálogo de construcciones con el modelo de distritos de dic. 2026. */
class ConstructionCatalogBaselineTest {

    private final MemoryTable<ConstructionType> types = new MemoryTable<>("fe_construction_type", 1);
    private final ConstructionTypeRepository repo = types.repository(ConstructionTypeRepository.class);

    @Test
    void laGranjaTrabajaAlAireLibreSinYacimientoYLaExtraccionVaDondeEsteElSuyo() {
        ConstructionCatalogBaseline.seed(repo);
        ConstructionType farm = type("CON10");
        assertEquals("TER01,TER02,TER04,TER08,TER09,TER10", farm.getDistricts());
        assertEquals("ZON01,ZON02,ZON15", farm.getRequiredZones());
        assertFalse(farm.isExtraction());
        assertTrue(farm.isOpenAir());
        assertEquals(1, farm.getJobs());
        assertEquals("*", type("CON05").getDistricts());
        assertTrue(types.rows().stream().noneMatch(t -> t.getDistricts().contains("DIS")));
        assertEquals(1, types.rows().stream().filter(ConstructionType::isOpenAir).count());
    }

    @Test
    void elOrbitalTieneGobiernoYGranjaHidroponica() {
        ConstructionCatalogBaseline.seed(repo);
        ConstructionType gov = type(ConstructionCatalogBaseline.GOVERNMENT_CODE);
        assertEquals(ConstructionKind.LOCAL_GOVERNMENT, gov.getKind());
        assertEquals("ORB", gov.getDistricts());
        assertEquals(ConstructionCatalogBaseline.GOVERNMENT_ENERGY, gov.getEnergy());
        assertEquals(ConstructionCatalogBaseline.GOVERNMENT_CREDITS, gov.getCreditsPerLevel());
        ConstructionType farm = type(ConstructionCatalogBaseline.HYDROPONICS_CODE);
        assertEquals(ConstructionCatalogBaseline.HYDROPONIC_BUILDING, farm.getProductionBuilding());
        assertFalse(farm.isExtraction());
        assertEquals("*,ORB", farm.getDistricts());
        assertEquals("", type("CON02").getRequiredZones(), "al hábitat lo limita la urbanizabilidad");
    }

    @Test
    void elAstilleroDeAntesPasaAPermanenteUnaSolaVez() {
        ConstructionCatalogBaseline.seed(repo);
        ConstructionType yard = type(ConstructionCatalogBaseline.SHIPYARD_CODE);
        assertEquals(ConstructionCatalogBaseline.SHIPYARD_ENERGY, yard.getEnergy());
        yard.setNotes("");
        yard.setEnergy(ConstructionCatalogBaseline.OLD_SHIPYARD_ENERGY);
        ConstructionCatalogBaseline.seed(repo);
        assertEquals(ConstructionCatalogBaseline.SHIPYARD_ENERGY, yard.getEnergy());
        assertEquals(ConstructionCatalogBaseline.SHIPYARD_NOTES, yard.getNotes());
        yard.setEnergy(ConstructionCatalogBaseline.OLD_SHIPYARD_ENERGY);
        ConstructionCatalogBaseline.seed(repo);
        assertEquals(ConstructionCatalogBaseline.OLD_SHIPYARD_ENERGY, yard.getEnergy(), "lo que cambie el personal, se queda");
    }

    @Test
    void unCatalogoAnteriorRecibeLoNuevoUnaSolaVez() {
        ConstructionCatalogBaseline.seed(repo);
        types.rows().stream().filter(t -> t.getKind() == ConstructionKind.LOCAL_GOVERNMENT
                || ConstructionCatalogBaseline.HYDROPONIC_BUILDING.equals(t.getProductionBuilding()))
                .toList().forEach(repo::delete);
        assertEquals(0, types.rows().stream().filter(t -> t.getKind() == ConstructionKind.LOCAL_GOVERNMENT).count());
        ConstructionCatalogBaseline.seed(repo);
        ConstructionCatalogBaseline.seed(repo);
        assertEquals(1, types.rows().stream().filter(t -> t.getKind() == ConstructionKind.LOCAL_GOVERNMENT).count());
        assertEquals(1, types.rows().stream()
                .filter(t -> ConstructionCatalogBaseline.HYDROPONIC_BUILDING.equals(t.getProductionBuilding())).count());
    }

    @Test
    void elDisenoDeProduccionSoloCambiaLoQueSigueComoEnElBorrador() {
        ConstructionCatalogBaseline.seed(repo);
        ConstructionType gov = type(ConstructionCatalogBaseline.GOVERNMENT_CODE);
        assertEquals(5, gov.getMaxLevel());
        assertEquals(4000, gov.getCostCredits());
        gov.setMaxLevel(3);
        gov.setCostCredits(800);
        type("CON18").setName("Astillero civil");
        ConstructionCatalogBaseline.seed(repo);
        assertEquals(5, gov.getMaxLevel());
        assertEquals(4000, gov.getCostCredits());
        assertEquals("Fábrica de vehículos civiles", type("CON18").getName());
        gov.setCostCredits(900); // editado en la herramienta
        gov.setMaxLevel(3);
        type("CON18").setName("Otra cosa");
        ConstructionCatalogBaseline.seed(repo);
        assertEquals(3, gov.getMaxLevel());
        assertEquals("Otra cosa", type("CON18").getName());
    }

    @Test
    void theCreditsGoUpTenTimesOnlyWhereTheOldDraftRemains() {
        ConstructionCatalogBaseline.seed(repo);
        ConstructionVariantsBaseline.seed(repo, new MemoryTable<com.microgames.fallenempire.colony.catalog.ConstructionModifier>(
                "fe_construction_modifier", 1).repository(
                com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository.class));
        assertEquals(ConstructionCreditScale.OLD_COSTS.size() + 12 + 1 + 1, types.rows().size(),
                "los almacenes de cada tipo, las reservas, el gobierno de distrito y los satélites son posteriores");
        for (ConstructionType t : types.rows()) {
            Integer old = ConstructionCreditScale.OLD_COSTS.get(t.getCode());
            if (old == null) {
                continue;
            }
            assertEquals(old * ConstructionCreditScale.SCALE, t.getCostCredits(), t.getName());
            t.setCostCredits(old);
        }
        type("CON27").setCreditsPerLevel(ConstructionCreditScale.OLD_GOVERNMENT_CREDITS);
        type("CON07").setCostCredits(175); // editado en la herramienta
        ConstructionCatalogBaseline.seed(repo);
        ConstructionCatalogBaseline.seed(repo);
        assertEquals(175, type("CON07").getCostCredits());
        assertEquals(2500, type("CON11").getCostCredits());
        assertEquals(4000, type("CON27").getCostCredits());
        assertEquals(ConstructionCatalogBaseline.GOVERNMENT_CREDITS, type("CON27").getCreditsPerLevel());
    }

    @Test
    void theOldJobsBecomeWorkSpacesAndTheHousingGrows() {
        ConstructionCatalogBaseline.seed(repo);
        type("CON07").setJobs(20);
        type("CON11").setJobs(40);
        type("CON12").setJobs(55); // editado en la herramienta con la escala antigua
        type("CON13").setJobs(3);  // editado ya con la nueva
        type("CON01").setHousing(100);
        type("CON02").setHousing(75); // editado en la herramienta
        ConstructionCatalogBaseline.seed(repo);
        ConstructionCatalogBaseline.seed(repo);
        assertEquals(1, type("CON07").getJobs());
        assertEquals(2, type("CON11").getJobs());
        assertEquals(3, type("CON12").getJobs());
        assertEquals(3, type("CON13").getJobs());
        assertEquals(500, type("CON01").getHousing());
        assertEquals(75, type("CON02").getHousing());
    }

    private ConstructionType type(String code) {
        return types.rows().stream().filter(t -> t.getCode().equals(code)).findFirst().orElseThrow();
    }
}
