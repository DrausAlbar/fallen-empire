package com.microgames.fallenempire.fleet.catalog.seed;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.fleet.rules.ColonizationRules;
import com.microgames.fallenempire.fleet.rules.ShipRecipes;

/**
 * Clases de carga del modo colonias (docs/plan-colonias.md 6.1): en el catálogo de naves, marcadas "solo modo
 * colonias" (no salen en las partidas tácticas ni en el equilibrio) y sin armas. Se añade la que falte por código; lo
 * que ya existe no se toca (después manda la herramienta, Catálogo → Naves). El valor es el de ShipValue para su firma,
 * velocidad y maniobrabilidad.
 */
public final class CargoClassBaseline {

    /** Dureza de escudo distinta de 0: una migración de batalla se repite mientras alguna clase tenga 0. */
    static final double SHIELD_HARDNESS = 10;

    private CargoClassBaseline() {
    }

    public static void ensure(FleetShipClassRepository classes) {
        cargo(classes, ShipRecipes.LIGHT_HAULER, "Carguero ligero", ShipSize.SMALL, 800, 2, 300, 120, 2.0,
                LightHaulerRedesign.CARGO, 449.4);
        cargo(classes, "HAULER_MEDIUM", "Carguero mediano", ShipSize.MEDIUM, 3000, 5, 1200, 80, 1.0, 2500, 1515.5);
        cargo(classes, "HAULER_HEAVY", "Carguero pesado", ShipSize.LARGE, 9000, 10, 4000, 50, 0.5, 10000, 4191.0);
        // Nave colonia (paso 9.1): sin bodega; se gasta al colonizar.
        cargo(classes, ColonizationRules.COLONY_SHIP, "Nave colonia", ShipSize.MEDIUM, 4000, 5, 1500, 60, 0.8, 0,
                1724.0);
    }

    private static void cargo(FleetShipClassRepository classes, String code, String name, ShipSize size, int hull,
                              int armor, int signature, int speed, double maneuverability, int cargo, double value) {
        if (classes.findByCode(code).isPresent()) {
            return;
        }
        ShipClass c = new ShipClass();
        c.setCode(code);
        c.setName(name);
        c.setSize(size);
        c.setHull(hull);
        c.setShield(0);
        c.setShieldHardness(SHIELD_HARDNESS);
        c.setArmor(armor);
        c.setSignature(signature);
        c.setSpeed(speed);
        c.setManeuverability(maneuverability);
        c.setMorale(50);
        c.setTargetPriority(0.5);
        c.setCargoCapacity(cargo);
        c.setColoniesOnly(true);
        c.setValue(value);
        c.setRole(cargo > 0 ? "Carga" : "Colonización");
        c.setUtilityShare(100);
        classes.save(c);
    }
}