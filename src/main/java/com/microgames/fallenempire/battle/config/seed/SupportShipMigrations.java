package com.microgames.fallenempire.battle.config.seed;

import com.microgames.fallenempire.battle.config.BattleSchemaCleanup;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;

/**
 * Pasos ensure* de la nave de apoyo y sus bahías de servicio.
 */
final class SupportShipMigrations {

    private SupportShipMigrations() {
    }

    /** Casco y escudo que repara cada bahía por nave (antes 500) y presupuesto de reabastecimiento (suministros). */
    static final double BAY_REPAIR = 150;

    static final double BAY_REPAIR_BEFORE = 500;

    static final double BAY_RESUPPLY_BUDGET = 100;

    /** Alcance de las bahías (unidades): a quién pueden reparar o reabastecer. */
    static final int BAY_RANGE = 600;

    /**
     * Las bahías reparan menos y reabastecen (antes lo hacían la capital y la nave de apoyo con resupplyAmmo), con
     * alcance en unidades; la capital cambia su arma de corta distancia (3 baterías secundarias) por 2 bahías.
     */
    static void ensureServiceBays(WeaponRepository weapons, ShipClassRepository classes,
                                   ShipClassWeaponRepository loadouts) {
        Weapon bay = weapons.findByCode("SERVICE_BAY").orElse(null);
        if (bay == null) {
            return;
        }
        boolean changed = false;
        if (Math.abs(bay.getRepairHull() - BAY_REPAIR_BEFORE) < 1e-9) {
            bay.setRepairHull(BAY_REPAIR);
            changed = true;
        }
        if (Math.abs(bay.getRepairShield() - BAY_REPAIR_BEFORE) < 1e-9) {
            bay.setRepairShield(BAY_REPAIR);
            changed = true;
        }
        if (bay.getResupplyBudget() <= 0) {
            bay.setResupplyBudget(BAY_RESUPPLY_BUDGET);
            changed = true;
        }
        if (bay.getRangeUnits() == BattleSchemaCleanup.unitsForZones(0)) {
            bay.setRangeUnits(BAY_RANGE);
            changed = true;
        }
        if (changed) {
            weapons.save(bay);
        }
        Long secondary = weapons.findByCode("SECONDARY_BATTERY").map(Weapon::getId).orElse(null);
        classes.findByCode("CAPITAL").ifPresent(c -> loadouts.findByShipClassId(c.getId()).stream()
                // por id: el arma de la ranura es perezosa y aquí no hay sesión abierta
                .filter(l -> l.getSlot() == 1 && l.getWeapon().getId().equals(secondary))
                .forEach(l -> {
                    l.setWeapon(bay);
                    l.setMounts(2);
                    loadouts.save(l);
                }));
    }

    /** Bahía de servicio: casco y escudo que repara cada montura por turno (no dispara). */
    static final double SERVICE_BAY_HULL = 50;

    static final double SERVICE_BAY_SHIELD = 50;

    /**
     * Nave de apoyo (mediana): repara con sus bahías de servicio al grupo propio más dañado de su zona y, más
     * adelante, dará suministros. Más casco y escudo que las medianas, con un escudo duro, y peor en todo lo demás
     * salvo la firma, muy baja. Armas: 2 antiaéreos y 4 bahías de servicio. Se crea una vez.
     */
    static void ensureSupportShip(ShipClassRepository classes, WeaponRepository weapons,
                                   ShipClassWeaponRepository loadouts) {
        if (weapons.findByCode("SERVICE_BAY").isEmpty()) {
            Weapon w = new Weapon();
            w.setCode("SERVICE_BAY");
            w.setName("Bahía de servicio");
            w.setDamage(0);
            w.setPenetration(0);
            w.setRangeUnits(BattleSchemaCleanup.unitsForZones(0));
            w.setCooldownTurns(0);
            w.setInterceptable(false);
            w.setMinIntel(IntelLevel.ANALYZING.threshold());
            w.setInterceptCapacity(0);
            w.setRepairHull(SERVICE_BAY_HULL);
            w.setRepairShield(SERVICE_BAY_SHIELD);
            weapons.save(w);
        }
        if (classes.findByCode("SUPPORT_SHIP").isPresent()) {
            return;
        }
        // código, nombre, casco, escudo, regen, blindaje, firma, velocidad, sensores, adquisición
        CatalogBaseline.ship(classes, "SUPPORT_SHIP", "Nave de apoyo", 1560, 900, 140, 20, 18, 50, 60, 0.3);
        ShipClass c = classes.findByCode("SUPPORT_SHIP").orElseThrow();
        c.setSize(ShipSize.MEDIUM);
        c.setShieldHardness(65);
        classes.save(c);
        CatalogBaseline.loadout(loadouts, classes, weapons, "SUPPORT_SHIP", "ANTI_AIR", 2, "SERVICE_BAY", 2);
    }
}
