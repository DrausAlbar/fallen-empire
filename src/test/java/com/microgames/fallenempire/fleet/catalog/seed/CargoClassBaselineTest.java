package com.microgames.fallenempire.fleet.catalog.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.config.ShipValue;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.fleet.ShipCosts;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Clases de carga y nave colonia: solo modo colonias, civiles, con su valor de ShipValue y sin repetir. */
class CargoClassBaselineTest {

    private final MemoryTable<ShipClass> classes = new MemoryTable<>("fe_ship_class", 1);

    @Test
    void theCargoClassesAreCivilAndOnlyForColonies() {
        FleetShipClassRepository repo = classes.repository(FleetShipClassRepository.class);
        CargoClassBaseline.ensure(repo);
        CargoClassBaseline.ensure(repo);
        assertEquals(4, classes.rows().size(), "no se repiten: tres cargueros y la nave colonia");
        for (ShipClass c : classes.rows()) {
            assertTrue(c.isColoniesOnly());
            assertTrue(ShipCosts.civil(c));
            assertTrue(c.getShieldHardness() > 0, "si no, una migración de batalla se repetiría en cada arranque");
            assertEquals(ShipValue.of(c), c.getValue(), 0.15, c.getCode());
        }
    }
}