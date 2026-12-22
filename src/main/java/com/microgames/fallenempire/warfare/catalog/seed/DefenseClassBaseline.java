package com.microgames.fallenempire.warfare.catalog.seed;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.colony.catalog.seed.ConstructionCatalogBaseline;
import com.microgames.fallenempire.fleet.FleetShipClassRepository;
import com.microgames.fallenempire.warfare.CombatLoadoutRepository;
import com.microgames.fallenempire.warfare.CombatWeaponRepository;

/**
 * Clases estáticas de las defensas del modo colonias (docs/plan-colonias.md 7.4): en el catálogo de naves, "solo modo
 * colonias" y con velocidad 0 (no se construyen en astilleros ni viajan). Las pone en combate cada nivel de una
 * construcción de defensa. Se añade la que falte por código, con sus armas si existen en el catálogo; lo que ya existe
 * no se toca (después manda la herramienta, Catálogo → Naves). Números de borrador.
 */
public final class DefenseClassBaseline {

    /** Dureza de escudo distinta de 0: una migración de batalla se repite mientras alguna clase tenga 0. */
    static final double SHIELD_HARDNESS = 40;

    private DefenseClassBaseline() {
    }

    public static void ensure(FleetShipClassRepository classes, CombatWeaponRepository weapons,
                              CombatLoadoutRepository loadouts) {
        ShipClass battery = defense(classes, ConstructionCatalogBaseline.BATTERY_CLASS, "Batería planetaria", 6000, 0,
                60, 3000, 2500);
        if (battery != null) {
            mount(loadouts, weapons, battery, 1, "HEAVY_CANNON", 2);
            mount(loadouts, weapons, battery, 2, "MEDIUM_CANNON", 2);
        }
        ShipClass platform = defense(classes, ConstructionCatalogBaseline.PLATFORM_CLASS,
                "Plataforma de defensa orbital", 4000, 3000, 30, 2500, 3000);
        if (platform != null) {
            mount(loadouts, weapons, platform, 1, "MEDIUM_CANNON", 4);
            mount(loadouts, weapons, platform, 2, "LIGHT_MISSILE", 2);
        }
    }

    /** Crea la clase si falta; devuelve la nueva, o null si ya existía. */
    private static ShipClass defense(FleetShipClassRepository classes, String code, String name, int hull, int shield,
                                     int armor, int signature, double value) {
        if (classes.findByCode(code).isPresent()) {
            return null;
        }
        ShipClass c = new ShipClass();
        c.setCode(code);
        c.setName(name);
        c.setSize(ShipSize.LARGE);
        c.setHull(hull);
        c.setShield(shield);
        c.setShieldHardness(SHIELD_HARDNESS);
        c.setArmor(armor);
        c.setSignature(signature);
        c.setSpeed(0);
        c.setManeuverability(0);
        c.setMorale(100);
        c.setTargetPriority(1);
        c.setColoniesOnly(true);
        c.setValue(value);
        c.setRole("Defensa");
        c.setDefenseShare(100);
        return classes.save(c);
    }

    private static void mount(CombatLoadoutRepository loadouts, CombatWeaponRepository weapons, ShipClass c, int slot,
                              String weaponCode, int mounts) {
        weapons.findByCode(weaponCode).ifPresent(w -> {
            ShipClassWeapon l = new ShipClassWeapon();
            l.setShipClass(c);
            l.setSlot(slot);
            l.setWeapon(w);
            l.setMounts(mounts);
            loadouts.save(l);
        });
    }
}
