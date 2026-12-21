package com.microgames.fallenempire.battle.config.seed;

import java.util.Map;

import com.microgames.fallenempire.battle.config.BattleSchemaCleanup;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.BattleZoneRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeModifierRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;

/**
 * Datos de una base de datos vacía: zonas, armas, clases, armas de cada clase y órdenes (cada bloque solo si su
 * tabla está vacía). Los valores actuales los ponen después los pasos ensure* de las demás clases.
 */
final class CatalogBaseline {

    private CatalogBaseline() {
    }

    static void seedZones(BattleZoneRepository repo) {
        if (repo.count() > 0) {
            return;
        }
        // eje, código, nombre (los anchos están en BattleRules.ZONE_WIDTHS)
        zone(repo, 0, "A_RESERVE", "Reserva (atacante)");
        zone(repo, 1, "A_REAR", "Retaguardia (atacante)");
        zone(repo, 2, "A_LINE", "Línea (atacante)");
        zone(repo, 3, "A_FRONT", "Frente (atacante)");
        zone(repo, 4, "NO_MANS_LAND", "Tierra de nadie");
        zone(repo, 5, "B_FRONT", "Frente (defensor)");
        zone(repo, 6, "B_LINE", "Línea (defensor)");
        zone(repo, 7, "B_REAR", "Retaguardia (defensor)");
        zone(repo, 8, "B_RESERVE", "Reserva (defensor)");
    }

    static void zone(BattleZoneRepository repo, int axis, String code, String name) {
        BattleZone z = new BattleZone();
        z.setAxisIndex(axis);
        z.setCode(code);
        z.setName(name);
        repo.save(z);
    }

    static void seedWeapons(WeaponRepository repo) {
        // código, nombre, daño, penetración, precisión, alcance, cooldown, interceptable, visMin, intercepción
        // (resolución, seguimiento, umbral de fijación, tamaño preferido y alcances: WeaponMigrations.WEAPON_PROFILES y siguientes)
        // Cooldown por arma y en turnos: el arma de corta distancia (ranura 1) dispara cada turno (0) y la de
        // distancia (ranura 2) recarga 1-2 turnos. Cada ranura del grupo lleva su propio turno de recarga.
        weapon(repo, "AUTOCANNON", "Autocañón", 21, 4, 0, 0, false, 2, 0);
        weapon(repo, "LIGHT_MISSILE", "Misil ligero", 89, 30, 1, 2, true, 2, 0);
        weapon(repo, "ASSAULT_CANNON", "Cañón de asalto", 34, 10, 1, 0, false, 2, 0);
        weapon(repo, "TORPEDO", "Torpedo", 377, 90, 1, 3, true, 2, 0);
        weapon(repo, "ANTI_AIR", "Antiaéreo", 21, 5, 0, 0, false, 2, 1);
        weapon(repo, "HEAVY_CANNON", "Cañón pesado", 144, 40, 2, 1, false, 2, 0);
        weapon(repo, "MEDIUM_CANNON", "Cañón medio", 55, 25, 1, 1, false, 2, 0);
        weapon(repo, "MAIN_BATTERY", "Batería principal", 610, 120, 4, 3, false, 1, 0);
        weapon(repo, "SECONDARY_BATTERY", "Batería secundaria", 55, 25, 1, 1, false, 2, 0);
        weapon(repo, "HEAVY_BATTERY", "Batería pesada", 233, 70, 4, 1, false, 1, 0);
    }

    static void weapon(WeaponRepository repo, String code, String name, double damage, double penetration,
                        int range, int cooldown, boolean interceptable,
                        int minVisibility, int interceptCapacity) {
        // minVisibility es el nivel de la siembra original: todas pasaron a disparar desde la posición fijada
        // (hoy Analizando).
        Weapon w = new Weapon();
        w.setCode(code);
        w.setName(name);
        w.setDamage(damage);
        w.setPenetration(penetration);
        w.setRangeUnits(BattleSchemaCleanup.unitsForZones(range));
        w.setCooldownTurns(cooldown);
        w.setInterceptable(interceptable);
        w.setMinIntel(IntelLevel.ANALYZING.threshold());
        w.setInterceptCapacity(interceptCapacity);
        WeaponMigrations.applyProfile(w);
        repo.save(w);
    }

    static void seedClasses(ShipClassRepository repo) {
        // código, nombre, casco, escudo, regen, blindaje, evasión, firma, velocidad, sensores, adquisición
        ship(repo, "LIGHT_FIGHTER", "Caza ligero", 120, 60, 15, 5, 10, 150, 20, 0.6);
        ship(repo, "HEAVY_FIGHTER", "Caza pesado", 240, 120, 24, 10, 15, 120, 20, 0.5);
        ship(repo, "DESTROYER", "Destructor", 960, 600, 120, 30, 30, 80, 40, 0.5);
        ship(repo, "CRUISER", "Crucero", 1560, 1000, 150, 50, 50, 60, 50, 0.4);
        ship(repo, "BATTLESHIP", "Acorazado", 4080, 1800, 180, 90, 100, 40, 40, 0.25);
        ship(repo, "CAPITAL", "Capital", 2520, 3600, 720, 60, 80, 50, 80, 0.4);
    }

    static void ship(ShipClassRepository repo, String code, String name, int hull, int shield, int shieldRegen,
                      int armor, int signature, int speed, int sensors, double acquisition) {
        ShipClass s = new ShipClass();
        s.setCode(code);
        s.setName(name);
        s.setHull(hull);
        s.setShield(shield);
        s.setShieldRegen(shieldRegen);
        s.setArmor(armor);
        s.setSignature(signature);
        s.setSpeed(speed);
        if ("CAPITAL".equals(code)) {
            s.setCommandRadius(2);
        }
        repo.save(s);
    }

    static void seedLoadouts(ShipClassWeaponRepository repo, ShipClassRepository classes, WeaponRepository weapons) {
        loadout(repo, classes, weapons, "LIGHT_FIGHTER", "AUTOCANNON", 2, "LIGHT_MISSILE", 1);
        loadout(repo, classes, weapons, "HEAVY_FIGHTER", "ASSAULT_CANNON", 2, "TORPEDO", 1);
        loadout(repo, classes, weapons, "DESTROYER", "ANTI_AIR", 4, "HEAVY_CANNON", 2);
        loadout(repo, classes, weapons, "CRUISER", "MEDIUM_CANNON", 2, "MAIN_BATTERY", 2);
        loadout(repo, classes, weapons, "BATTLESHIP", "SECONDARY_BATTERY", 4, "MAIN_BATTERY", 3);
        loadout(repo, classes, weapons, "CAPITAL", "SECONDARY_BATTERY", 4, "HEAVY_BATTERY", 2);
    }

    static void loadout(ShipClassWeaponRepository repo, ShipClassRepository classes, WeaponRepository weapons,
                         String classCode, String weapon1, int mounts1, String weapon2, int mounts2) {
        ShipClass sc = classes.findByCode(classCode).orElseThrow();
        slot(repo, sc, 1, weapons.findByCode(weapon1).orElseThrow(), mounts1);
        slot(repo, sc, 2, weapons.findByCode(weapon2).orElseThrow(), mounts2);
    }

    static void slot(ShipClassWeaponRepository repo, ShipClass sc, int slot, Weapon weapon, int mounts) {
        ShipClassWeapon scw = new ShipClassWeapon();
        scw.setShipClass(sc);
        scw.setSlot(slot);
        scw.setWeapon(weapon);
        scw.setMounts(mounts);
        repo.save(scw);
    }

    static void seedOrders(OrderTypeRepository repo, OrderTypeModifierRepository modRepo, ShipClassRepository classes) {
        Map<String, ShipClass> byCode = new java.util.HashMap<>();
        classes.findAll().forEach(c -> byCode.put(c.getCode(), c));

        // Mantener posición: orden predeterminada neutra, cualquier clase
        order(repo, "HOLD", "Mantener posición", 100, 1, 0, 0, true, true);

        order(repo, "FALL_BACK", "Repliegue", 100, 1, 0, -1, false, false);   // la Retirada se crea en ensureStructuralOrders
    }

    static OrderType order(OrderTypeRepository repo, String code, String name, int commitment, int duration,
                            int cooldown, int zoneOffset, boolean autoReturn, boolean inRandomPool) {
        OrderType o = new OrderType();
        o.setCode(code);
        o.setName(name);
        o.setCommitmentPercent(commitment);
        o.setDurationTurns(duration);
        o.setCooldownTurns(cooldown);
        o.setZoneOffset(zoneOffset);
        o.setAutoReturn(autoReturn);
        o.setInRandomPool(inRandomPool);
        return repo.save(o);
    }
}
