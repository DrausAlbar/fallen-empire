package com.microgames.fallenempire.colony.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.DistrictSpecialization;
import com.microgames.fallenempire.colony.catalog.ModifierEffect;

/** Lo que da el gobierno de distrito y a qué edificios mejora cada especialización. */
class DistrictBonusTest {

    private static ConstructionType office() {
        ConstructionType t = new ConstructionType("OFF", "Gobierno", ConstructionKind.DISTRICT_OFFICE);
        t.setDistrictProductionPercent(20);
        t.setMaxLevel(3);
        return t;
    }

    private static ConstructionType producer(String building, boolean extraction, int energy) {
        ConstructionType t = new ConstructionType("X", "X", ConstructionKind.PRODUCTION);
        t.setProductionBuilding(building);
        t.setExtraction(extraction);
        t.setEnergy(energy);
        return t;
    }

    private static final ConstructionType FARM = producer("BLD006", false, -1);
    private static final ConstructionType SOLAR = producer("BLD002", false, 12);
    private static final ConstructionType HOMES = new ConstructionType("H", "Viviendas", ConstructionKind.HOUSING);

    @Test
    void cadaEdificioEsDeUnaEspecializacionODeNinguna() {
        assertEquals(Optional.of(DistrictSpecialization.FARMING), DistrictSpecialization.of(FARM));
        assertEquals(Optional.of(DistrictSpecialization.FARMING), DistrictSpecialization.of(producer("BLD018", false, -3)));
        assertEquals(Optional.of(DistrictSpecialization.FARMING), DistrictSpecialization.of(producer("BLD011", false, -2)));
        assertEquals(Optional.of(DistrictSpecialization.EXTRACTION), DistrictSpecialization.of(producer("BLD003", true, -2)));
        assertEquals(Optional.of(DistrictSpecialization.EXTRACTION), DistrictSpecialization.of(producer("BLD019", false, -2)));
        assertEquals(Optional.of(DistrictSpecialization.ENERGY), DistrictSpecialization.of(SOLAR));
        assertEquals(Optional.of(DistrictSpecialization.INDUSTRY), DistrictSpecialization.of(producer("BLD007", false, -4)));
        assertEquals(Optional.of(DistrictSpecialization.HOUSING), DistrictSpecialization.of(HOMES));
        assertEquals(Optional.empty(), DistrictSpecialization.of(office()));
    }

    @Test
    void laEspecializacionSeSumaALoGeneralSoloEnSusEdificios() {
        DistrictBonus farming = DistrictBonus.of(office(), 3, "FARMING");
        assertEquals(30, farming.percent(FARM, ModifierEffect.PRODUCTION));
        assertEquals(20, farming.percent(producer("BLD003", true, -2), ModifierEffect.PRODUCTION));
        DistrictBonus energy = DistrictBonus.of(office(), 3, "ENERGY");
        assertEquals(10, energy.percent(SOLAR, ModifierEffect.ENERGY), "la energía no lleva lo general");
        assertEquals(20, energy.percent(FARM, ModifierEffect.PRODUCTION));
        assertEquals(10, DistrictBonus.of(office(), 3, "HOUSING").percent(HOMES, ModifierEffect.HOUSING));
    }

    @Test
    void sinNivelTresNoHayEspecializacion() {
        assertNull(DistrictBonus.of(office(), 2, "FARMING").specialization());
        assertEquals(15, DistrictBonus.of(office(), 2, "FARMING").percent(FARM, ModifierEffect.PRODUCTION));
        assertNull(DistrictBonus.of(office(), 3, "").specialization());
        assertEquals(0, DistrictBonus.NONE.percent(FARM, ModifierEffect.PRODUCTION));
    }

    @Test
    void loGeneralSeReparteEntreLosNiveles() {
        ConstructionType office = office();
        assertEquals(0, DistrictBonus.general(office, 0));
        assertEquals(10, DistrictBonus.general(office, 1));
        assertEquals(15, DistrictBonus.general(office, 2));
        assertEquals(20, DistrictBonus.general(office, 3));
        office.setMaxLevel(1);
        assertEquals(20, DistrictBonus.general(office, 1), "de un solo nivel, entero");
        assertEquals(20, DistrictBonus.general(office, 3), "si el personal baja el máximo después");
    }

    @Test
    void losNombresCabenEnSuColumna() {
        assertTrue(Arrays.stream(DistrictSpecialization.values()).allMatch(s -> s.name().length() <= 10));
    }
}
