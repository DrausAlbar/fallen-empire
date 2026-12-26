package com.microgames.fallenempire.fleet.catalog.seed;

import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.fleet.ShipCosts;
import com.microgames.fallenempire.fleet.catalog.ShipCost;
import com.microgames.fallenempire.fleet.catalog.ShipCostRepository;
import com.microgames.fallenempire.fleet.rules.ShipCostDraft;
import com.microgames.fallenempire.fleet.rules.ShipRecipes;

/**
 * Pasa el carguero ligero ya guardado a su bodega y su receta nuevas (26-12-2026, {@link ShipRecipes}). Solo cambia lo que
 * sigue como en el borrador anterior.
 */
final class LightHaulerRedesign {

    static final int OLD_CARGO = 500;
    static final int CARGO = 100;
    /** El valor con el que salió su borrador anterior. */
    static final double OLD_VALUE = 449.4;

    private LightHaulerRedesign() {
    }

    static void ensure(FleetShipClassRepository classes, ShipCostRepository costs) {
        classes.findByCode(ShipRecipes.LIGHT_HAULER).filter(c -> c.getCargoCapacity() == OLD_CARGO).ifPresent(c -> {
            c.setCargoCapacity(CARGO);
            classes.save(c);
        });
        costs.findByClassCode(ShipRecipes.LIGHT_HAULER).ifPresent(saved -> {
            if (recipe(saved)) {
                costs.save(saved);
            }
        });
    }

    private static boolean recipe(ShipCost saved) {
        ShipCostDraft.Draft old = ShipCostDraft.of(OLD_VALUE, true);
        ShipCostDraft.Draft now = ShipRecipes.of(ShipRecipes.LIGHT_HAULER).orElseThrow();
        boolean goods = ShipCosts.inputs(saved.getInputs()).equals(old.inputs());
        boolean credits = saved.getCredits() == old.credits();
        if (goods) {
            saved.setInputs(ShipCosts.format(now.inputs()));
        }
        if (credits) {
            saved.setCredits(now.credits());
        }
        return goods || credits;
    }
}
