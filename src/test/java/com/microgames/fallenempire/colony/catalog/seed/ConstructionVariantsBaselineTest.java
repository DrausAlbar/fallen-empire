package com.microgames.fallenempire.colony.catalog.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.catalog.ConstructionModifier;
import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;
import com.microgames.fallenempire.colony.rules.BuildRules;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** El borrador de las variantes por zona (D.5b): construcciones nuevas, zonas excluidas y modificadores. */
class ConstructionVariantsBaselineTest {

    private final MemoryTable<ConstructionType> types = new MemoryTable<>("fe_construction_type", 1);
    private final MemoryTable<ConstructionModifier> modifiers = new MemoryTable<>("fe_construction_modifier", 1);
    private final ConstructionTypeRepository repo = types.repository(ConstructionTypeRepository.class);
    private final ConstructionModifierRepository mods = modifiers.repository(ConstructionModifierRepository.class);

    ConstructionVariantsBaselineTest() {
        ConstructionCatalogBaseline.seed(repo);
        ConstructionVariantsBaseline.seed(repo, mods);
    }

    private ConstructionType type(String code) {
        return repo.findByCode(code).orElseThrow();
    }

    private int percent(String code, String zone, ModifierEffect effect) {
        return mods.findByConstructionCode(code).stream()
                .filter(m -> m.getZoneCode().equals(zone) && m.getEffect() == effect)
                .mapToInt(ConstructionModifier::getPercent).findFirst().orElse(0);
    }

    @Test
    void elAguaTieneUnaVariantePorZona() {
        ConstructionType well = type("CON05");
        assertEquals("Pozo", well.getName());
        assertEquals(List.of("ZON03", "ZON14", "ZON16"), well.excludedZoneCodes());
        BuildRules.Site ice = new BuildRules.Site(1, "TER04", java.util.Set.of("ZON03"), "BLD001", 3);
        BuildRules.Site coast = new BuildRules.Site(1, "TER04", java.util.Set.of("ZON01", "ZON04"), "BLD001", 3);
        assertEquals(BuildRules.EXCLUDED_ZONE, BuildRules.placeProblem(well, ice));
        assertEquals(null, BuildRules.placeProblem(type(ConstructionVariantsBaseline.DEICER_CODE), ice));
        assertEquals(null, BuildRules.placeProblem(well, coast), "en la costa, pozo o desalinizadora");
        ConstructionType desalination = type(ConstructionVariantsBaseline.DESALINATION_CODE);
        assertEquals("RES000", desalination.getAmbientResource());
        assertEquals(-3, desalination.getEnergy());
        assertEquals(BuildRules.ON_DEPOSIT, BuildRules.placeProblem(desalination, coast), "sin yacimiento");
        assertEquals(null, BuildRules.placeProblem(desalination, coast.withDeposit("")));
        assertEquals(BuildRules.NO_ZONE, BuildRules.placeProblem(desalination, ice.withDeposit("")));
        assertTrue(mods.findByConstructionCode("CON05").isEmpty(), "el pozo, sin bonificaciones");
    }

    @Test
    void laPlantaSolarVaEnTodasPartesMenosEnLasNubesYEnElOrbital() {
        ConstructionType solar = type("CON06");
        assertEquals("Planta solar", solar.getName());
        assertEquals(null, BuildRules.placeProblem(solar, new BuildRules.Site(0, "", java.util.Set.of(), "", 6)));
        assertEquals(null, BuildRules.placeProblem(solar,
                new BuildRules.Site(1, "TER01", java.util.Set.of("ZON17"), "", 3)), "en tóxico, sí");
        assertEquals(BuildRules.EXCLUDED_ZONE, BuildRules.placeProblem(solar,
                new BuildRules.Site(1, "TER07", java.util.Set.of("ZON09"), "", 3)));
        ConstructionType geothermal = type(ConstructionVariantsBaseline.GEOTHERMAL_CODE);
        assertEquals(null, BuildRules.placeProblem(geothermal,
                new BuildRules.Site(1, "TER13", java.util.Set.of("ZON16"), "", 3)), "géiseres");
        assertEquals(BuildRules.NO_ZONE, BuildRules.placeProblem(geothermal,
                new BuildRules.Site(1, "TER01", java.util.Set.of("ZON01"), "", 3)));
    }

    @Test
    void geotermicaYGobiernoNoDependenDelSol() {
        ConstructionType geo = type(ConstructionVariantsBaseline.GEOTHERMAL_CODE);
        assertFalse(geo.isSolar());
        assertEquals(List.of("ZON05", "TER05", "TER13"), geo.requiredZoneCodes());
        assertEquals(ConstructionVariantsBaseline.GEOTHERMAL_ENERGY, geo.getEnergy());
        assertFalse(type(ConstructionCatalogBaseline.GOVERNMENT_CODE).isSolar());
        assertTrue(type("CON06").isSolar(), "la planta solar sí");
    }

    @Test
    void enLasNubesLaCosechadoraYFueraLaGasifera() {
        BuildRules.Site clouds = new BuildRules.Site(1, "TER07", java.util.Set.of("ZON09"), "BLD005", 5);
        BuildRules.Site swamp = new BuildRules.Site(1, "TER10", java.util.Set.of("ZON17"), "BLD005", 5);
        ConstructionType harvester = type(ConstructionVariantsBaseline.HARVESTER_CODE);
        assertEquals(BuildRules.EXCLUDED_ZONE, BuildRules.placeProblem(type("CON09"), clouds));
        assertEquals(null, BuildRules.placeProblem(harvester, clouds));
        assertEquals(null, BuildRules.placeProblem(type("CON09"), swamp));
        assertEquals(BuildRules.NO_ZONE, BuildRules.placeProblem(harvester, swamp));
    }

    @Test
    void granjaViviendasMinasEIndustriaPesadaCambianConLasZonas() {
        assertEquals(List.of("ZON07"), type("CON10").excludedZoneCodes());
        assertEquals(-20, percent("CON10", "ZON02", ModifierEffect.PRODUCTION));
        assertEquals(20, percent("CON10", "ZON12", ModifierEffect.PRODUCTION), "suelo fértil");
        assertTrue(mods.findByConstructionCode("CON01").isEmpty(), "las viviendas rinden siempre al 100 %");
        assertTrue(mods.findByConstructionCode("CON33").isEmpty(), "la cosechadora solo saca su yacimiento");
        assertEquals(List.of("ZON08"), type("CON11").excludedZoneCodes());
        assertEquals(List.of("ZON09"), type("CON17").excludedZoneCodes(), "la electrónica es industria ligera");
    }

    @Test
    void seAplicaUnaSolaVezYNoPisaLoEditado() {
        int count = types.rows().size();
        int modCount = modifiers.rows().size();
        ConstructionType farm = type("CON10");
        farm.setExcludedZones("");
        repo.save(farm);
        mods.delete(mods.findByConstructionCode("CON10").get(0));
        ConstructionVariantsBaseline.seed(repo, mods);
        assertEquals(count, types.rows().size());
        assertEquals(modCount - 1, modifiers.rows().size());
        assertTrue(type("CON10").excludedZoneCodes().isEmpty());
    }
}
