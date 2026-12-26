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
import com.microgames.fallenempire.testsupport.MemoryTable;

/** El paso de un catálogo ya cargado a dónde van los productores de energía y de agua. */
class EnergyWaterPlacementTest {

    private final MemoryTable<ConstructionType> types = new MemoryTable<>("fe_construction_type", 1);
    private final MemoryTable<ConstructionModifier> modifiers = new MemoryTable<>("fe_construction_modifier", 1);
    private final ConstructionTypeRepository repo = types.repository(ConstructionTypeRepository.class);
    private final ConstructionModifierRepository mods = modifiers.repository(ConstructionModifierRepository.class);
    private final Map<String, String> fresh;

    /** Un catálogo como el que hay cargado antes del cambio. */
    EnergyWaterPlacementTest() {
        ConstructionCatalogBaseline.seed(repo);
        ConstructionVariantsBaseline.seed(repo, mods);
        List.copyOf(modifiers.rows()).forEach(mods::delete); // las de ahora las pone PlaceBonuses, después
        fresh = shape();
        type("CON06").setName("Planta eléctrica");
        type("CON06").setDistricts("*");
        type("CON06").setExcludedZones("");
        type("CON32").setRequiredZones("ZON05,TER05");
        type("CON32").setNotes("Energía del calor del planeta: más que la planta eléctrica y sin depender de la estrella.");
        type("CON30").setNotes("Saca el agua de los yacimientos helados, con más rendimiento y más energía que el pozo.");
        type("CON31").setNotes("Saca el agua del mar en la costa, con algo más de rendimiento y de energía que el pozo.");
        type("CON31").setEnergy(-2);
        type("CON31").setAmbientResource("");
        modifier("CON06", "ZON02", ModifierEffect.ENERGY, 20);
        modifier("CON06", "ZON06", ModifierEffect.ENERGY, 50);
        modifier("CON31", "ZON04", ModifierEffect.PRODUCTION, 20);
        List.of("ZON03", "ZON14", "ZON16").forEach(z -> modifier("CON30", z, ModifierEffect.PRODUCTION, 50));
    }

    private ConstructionType type(String code) {
        return repo.findByCode(code).orElseThrow();
    }

    private void modifier(String code, String zone, ModifierEffect effect, int percent) {
        mods.save(new ConstructionModifier(code, zone, effect, percent));
    }

    private Map<String, String> shape() {
        Map<String, String> out = new TreeMap<>();
        types.rows().forEach(t -> out.put(t.getCode(), String.join("|", t.getName(), t.getDistricts(),
                t.getRequiredZones(), t.getExcludedZones(), t.getAmbientResource(), "" + t.getEnergy(), t.getNotes())));
        modifiers.rows().forEach(m -> out.put(m.getConstructionCode() + " " + m.getZoneCode() + " " + m.getEffect() + " "
                + m.getPercent(), ""));
        return out;
    }

    @Test
    void elBorradorAnteriorAcabaIgualQueUnCatalogoNuevoYRepetirloNoCambiaNada() {
        EnergyWaterPlacement.ensure(repo, mods);
        assertEquals(fresh, shape());
        EnergyWaterPlacement.ensure(repo, mods);
        assertEquals(fresh, shape());
    }

    @Test
    void respetaLoQueCambioElPersonal() {
        type("CON06").setName("Central");
        type("CON31").setEnergy(-5);
        type("CON32").setRequiredZones("ZON05");
        mods.findByConstructionCode("CON31").forEach(m -> m.setPercent(35));
        EnergyWaterPlacement.ensure(repo, mods);
        assertEquals("Central", type("CON06").getName());
        assertEquals(-5, type("CON31").getEnergy());
        assertEquals("ZON05", type("CON32").getRequiredZones());
        assertEquals(35, mods.findByConstructionCode("CON31").get(0).getPercent());
    }

    @Test
    void unCatalogoConLasBonificacionesDeAhoraNoLasPierde() {
        mods.findByConstructionCode("CON06").forEach(mods::delete);
        PlaceBonuses.seed(repo, mods);
        int solar = mods.findByConstructionCode("CON06").size();
        EnergyWaterPlacement.ensure(repo, mods);
        assertEquals(solar, mods.findByConstructionCode("CON06").size(), "la de árido vale lo mismo que la de antes");
    }

    @Test
    void unaBonificacionPuestaDespuesNoSeBorraAlArrancar() {
        EnergyWaterPlacement.ensure(repo, mods);
        modifier("CON06", "ZON06", ModifierEffect.ENERGY, 50);
        modifier("CON30", "ZON03", ModifierEffect.PRODUCTION, 50);
        EnergyWaterPlacement.ensure(repo, mods);
        assertEquals(1, mods.findByConstructionCode("CON06").size());
        assertTrue(mods.findByConstructionCode("CON30").stream().anyMatch(m -> m.getPercent() == 50));
    }
}
