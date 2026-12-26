package com.microgames.fallenempire.colony.catalog.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.catalog.ConstructionModifier;
import com.microgames.fallenempire.colony.catalog.ConstructionModifierRepository;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** El paso de un catálogo ya cargado a dónde van la mina, la cantera y la gasífera. */
class ExtractorPlacementTest {

    private final MemoryTable<ConstructionType> types = new MemoryTable<>("fe_construction_type", 1);
    private final MemoryTable<ConstructionModifier> modifiers = new MemoryTable<>("fe_construction_modifier", 1);
    private final ConstructionTypeRepository repo = types.repository(ConstructionTypeRepository.class);
    private final ConstructionModifierRepository mods = modifiers.repository(ConstructionModifierRepository.class);

    /** Un catálogo como el que hay cargado antes del cambio. */
    ExtractorPlacementTest() {
        ConstructionCatalogBaseline.seed(repo);
        ConstructionVariantsBaseline.seed(repo, mods);
        List.copyOf(modifiers.rows()).forEach(mods::delete); // las de ahora las pone PlaceBonuses, después
        gas().setExcludedZones("");
        List.of("CON07", "CON08").forEach(this::asteroidBonus);
    }

    private ConstructionType gas() {
        return repo.findByCode("CON09").orElseThrow();
    }

    private void asteroidBonus(String code) {
        mods.save(new ConstructionModifier(code, "TER06", ModifierEffect.PRODUCTION, 20));
    }

    @Test
    void quitaElBonoDeLosAsteroidesYSacaLaGasiferaDeLasNubesUnaSolaVez() {
        ExtractorPlacement.ensure(repo, mods);
        assertEquals("ZON09", gas().getExcludedZones());
        assertTrue(mods.findByConstructionCode("CON07").isEmpty());
        assertTrue(mods.findByConstructionCode("CON08").isEmpty());
        asteroidBonus("CON07");
        ExtractorPlacement.ensure(repo, mods);
        assertEquals(1, mods.findByConstructionCode("CON07").size(), "uno puesto después no se borra");
    }

    @Test
    void respetaLoQueCambioElPersonal() {
        gas().setExcludedZones("ZON13");
        ExtractorPlacement.ensure(repo, mods);
        assertEquals("ZON13", gas().getExcludedZones());
        assertEquals(1, mods.findByConstructionCode("CON07").size());
    }
}
