package com.microgames.fallenempire.colony.catalog.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** El gobierno de distrito, de un nivel a tres para poder especializar el distrito. */
class DistrictOfficeLevelsTest {

    private final MemoryTable<ConstructionType> types = new MemoryTable<>("fe_construction_type", 1);
    private final ConstructionTypeRepository repo = types.repository(ConstructionTypeRepository.class);

    DistrictOfficeLevelsTest() {
        ConstructionCatalogBaseline.seed(repo);
    }

    private ConstructionType office() {
        return repo.findByCode(ConstructionCatalogBaseline.DISTRICT_OFFICE_CODE).orElseThrow();
    }

    private void old(int maxLevel) {
        office().setMaxLevel(maxLevel);
        office().setNotes(OfficeBatteryPlacement.OFFICE_NOTES);
    }

    @Test
    void elDeUnNivelPasaATresUnaSolaVez() {
        assertEquals(3, office().getMaxLevel(), "catálogo nuevo");
        old(1);
        DistrictOfficeLevels.ensure(repo);
        assertEquals(3, office().getMaxLevel());
        assertEquals(DistrictOfficeLevels.NOTES, office().getNotes());
        office().setMaxLevel(1);
        DistrictOfficeLevels.ensure(repo);
        assertEquals(1, office().getMaxLevel(), "lo que cambia después el personal se queda");
    }

    @Test
    void respetaLosNivelesQuePusoElPersonal() {
        old(5);
        DistrictOfficeLevels.ensure(repo);
        assertEquals(5, office().getMaxLevel());
    }
}
