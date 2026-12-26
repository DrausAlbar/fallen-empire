package com.microgames.fallenempire.colony.catalog.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import com.microgames.fallenempire.colony.rules.ZoneModifiers;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Lo que cambian los climas, las características y los terrenos, y el paso de un catálogo ya cargado. */
class PlaceBonusesTest {

    private final MemoryTable<ConstructionType> types = new MemoryTable<>("fe_construction_type", 1);
    private final MemoryTable<ConstructionModifier> modifiers = new MemoryTable<>("fe_construction_modifier", 1);
    private final ConstructionTypeRepository repo = types.repository(ConstructionTypeRepository.class);
    private final ConstructionModifierRepository mods = modifiers.repository(ConstructionModifierRepository.class);

    PlaceBonusesTest() {
        ConstructionCatalogBaseline.seed(repo);
        ConstructionVariantsBaseline.seed(repo, mods);
    }

    private int percent(String code, ModifierEffect effect, String... places) {
        return ZoneModifiers.of(modifiers.rows()).percent(code, effect, List.of(places));
    }

    private Map<String, Integer> shape() {
        Map<String, Integer> out = new TreeMap<>();
        modifiers.rows().forEach(m -> out.put(m.getConstructionCode() + " " + m.getZoneCode() + " " + m.getEffect(),
                m.getPercent()));
        return out;
    }

    @Test
    void cadaBonificacionEsDeUnEdificioDelBorradorYEstaUnaVez() {
        assertEquals(PlaceBonuses.ALL.size(), modifiers.rows().size());
        for (PlaceBonuses.Bonus b : PlaceBonuses.ALL) {
            assertEquals(b.building(), repo.findByCode(b.code()).orElseThrow().getProductionBuilding(), b.code());
            assertEquals(b.percent(), percent(b.code(), b.effect(), b.place()), b.toString());
        }
    }

    @Test
    void lasDeUnMismoDistritoSeSuman() {
        assertEquals(50, percent("CON10", ModifierEffect.PRODUCTION, "ZON15", "ZON12", "TER08"),
                "granja en un bosque tropical con suelo fértil");
        assertEquals(-40, percent("CON10", ModifierEffect.PRODUCTION, "ZON02", "ZON06", "TER01"));
        assertEquals(40, percent("CON06", ModifierEffect.ENERGY, "ZON02", "ZON06", "TER11"));
        assertEquals(40, percent("CON30", ModifierEffect.PRODUCTION, "ZON16", "TER12"));
    }

    @Test
    void laActividadGeotermicaSoloPermiteLaPlanta() {
        assertEquals(0, percent("CON32", ModifierEffect.ENERGY, "ZON01", "ZON05", "TER01"));
        assertEquals(30, percent("CON32", ModifierEffect.ENERGY, "ZON13", "ZON05", "TER05"));
    }

    /** Un catálogo cargado antes: solo la granja, con sus porcentajes de entonces. */
    private void makeOld(int arid, int fertile) {
        List.copyOf(modifiers.rows()).forEach(mods::delete);
        mods.save(new ConstructionModifier("CON10", "ZON02", ModifierEffect.PRODUCTION, arid));
        mods.save(new ConstructionModifier("CON10", "ZON12", ModifierEffect.PRODUCTION, fertile));
    }

    @Test
    void elBorradorAnteriorAcabaIgualQueUnCatalogoNuevoUnaSolaVez() {
        Map<String, Integer> fresh = shape();
        makeOld(-30, 50);
        PlaceBonuses.ensure(repo, mods);
        assertEquals(fresh, shape());
        mods.findByConstructionCode("CON07").forEach(mods::delete);
        PlaceBonuses.ensure(repo, mods);
        assertTrue(mods.findByConstructionCode("CON07").isEmpty(), "lo que quita después el personal no vuelve");
    }

    @Test
    void noPisaLoCambiadoPorElPersonal() {
        makeOld(-45, 50);
        mods.save(new ConstructionModifier("CON07", "TER03", ModifierEffect.PRODUCTION, 35));
        PlaceBonuses.ensure(repo, mods);
        assertEquals(-45, percent("CON10", ModifierEffect.PRODUCTION, "ZON02"));
        assertEquals(35, percent("CON07", ModifierEffect.PRODUCTION, "TER03"));
        assertEquals(20, percent("CON10", ModifierEffect.PRODUCTION, "ZON12"));
    }
}
