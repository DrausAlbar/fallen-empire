package com.microgames.fallenempire.battle.config.seed;

import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;

/**
 * Pasos ensure* de las armas de cada clase: ranuras, reparto, bengalas y tercera ranura.
 */
final class LoadoutMigrations {

    private LoadoutMigrations() {
    }

    /** Clases cuyo arma 1 era la de distancia: se intercambian para que la 1 sea siempre la de corta distancia. */
    static final Map<String, String> LONG_RANGE_PRIMARY = Map.of(
            "BATTLESHIP", "MAIN_BATTERY",
            "CAPITAL", "HEAVY_BATTERY");

    /** Un arma (por código) y sus monturas en una ranura. */
    record Mount(String weapon, int mounts) {
    }

    /** Armamento de una clase antes y después del cambio: ranura 1 (corta distancia) y ranura 2 (distancia). */
    record LoadoutChange(Mount oldShort, Mount oldLong, Mount newShort, Mount newLong) {

        /** Lo que la ranura 1 o 2 tenía antes. */
        Mount before(int slot) {
            return slot == 1 ? oldShort : oldLong;
        }

        /** Lo que la ranura 1 o 2 pasa a tener. */
        Mount after(int slot) {
            return slot == 1 ? newShort : newLong;
        }
    }

    /** Armamento nuevo por clase. La ranura 1 sigue siendo la de corta distancia. */
    static final Map<String, LoadoutChange> LOADOUT_REBALANCE = Map.of(
            "LIGHT_FIGHTER", new LoadoutChange(
                    new Mount("AUTOCANNON", 4), new Mount("LIGHT_MISSILE", 1),
                    new Mount("AUTOCANNON", 2), new Mount("LIGHT_MISSILE", 1)),
            "HEAVY_FIGHTER", new LoadoutChange(
                    new Mount("ASSAULT_CANNON", 4), new Mount("TORPEDO", 1),
                    new Mount("ASSAULT_CANNON", 2), new Mount("TORPEDO", 1)),
            "DESTROYER", new LoadoutChange(
                    new Mount("ANTI_AIR", 6), new Mount("HEAVY_CANNON", 2),
                    new Mount("ANTI_AIR", 4), new Mount("HEAVY_CANNON", 2)),
            "BATTLESHIP", new LoadoutChange(
                    new Mount("SECONDARY_BATTERY", 10), new Mount("MAIN_BATTERY", 4),
                    new Mount("SECONDARY_BATTERY", 4), new Mount("MAIN_BATTERY", 3)),
            "CAPITAL", new LoadoutChange(
                    new Mount("MEDIUM_CANNON", 6), new Mount("HEAVY_BATTERY", 3),
                    new Mount("SECONDARY_BATTERY", 4), new Mount("HEAVY_BATTERY", 2)),
            "SUPPORT_SHIP", new LoadoutChange(
                    new Mount("ANTI_AIR", 2), new Mount("SERVICE_BAY", 4),
                    new Mount("ANTI_AIR", 2), new Mount("SERVICE_BAY", 2)));

    /**
     * Armamento nuevo: caza ligero 2 autocañones y 1 misil ligero, pesado 2 cañones de asalto y 1 torpedo, destructor
     * 4 antiaéreos y 2 cañones pesados, acorazado 4 baterías secundarias y
     * 3 principales, capital 4 baterías secundarias y 2 pesadas, nave de apoyo 2 antiaéreos y 2 bahías de servicio.
     * Cada ranura solo cambia si sigue con el arma y las monturas anteriores.
     */
    static void ensureLoadoutRebalance(ShipClassRepository classes, WeaponRepository weapons,
                                        ShipClassWeaponRepository repo) {
        LOADOUT_REBALANCE.forEach((code, v) -> classes.findByCode(code).ifPresent(sc -> {
            for (ShipClassWeapon s : repo.findByShipClassId(sc.getId())) {
                int slot = s.getSlot();
                if (slot != 1 && slot != 2) {
                    continue;
                }
                Mount from = v.before(slot);
                Mount to = v.after(slot);
                Weapon oldWeapon = weapons.findByCode(from.weapon()).orElse(null);
                Weapon newWeapon = weapons.findByCode(to.weapon()).orElse(null);
                // por id: fuera de una transacción el arma de la ranura es un proxy lazy
                if (oldWeapon == null || newWeapon == null || !s.getWeapon().getId().equals(oldWeapon.getId())
                        || s.getMounts() != from.mounts()) {
                    continue;
                }
                s.setWeapon(newWeapon);
                s.setMounts(to.mounts());
                repo.save(s);
            }
        }));
    }

    /**
     * El arma 1 de cada clase es la de corta distancia y la 2 la de distancia. En las clases que lo tenían al revés
     * se intercambian arma y cantidad entre las ranuras (solo mientras la ranura 1 tenga aún el arma de distancia).
     */
    static void ensureLoadoutSlots(ShipClassRepository classes, WeaponRepository weapons,
                                    ShipClassWeaponRepository repo) {
        LONG_RANGE_PRIMARY.forEach((classCode, longWeapon) -> classes.findByCode(classCode).ifPresent(sc -> {
            List<ShipClassWeapon> slots = repo.findByShipClassId(sc.getId());
            ShipClassWeapon first = slots.stream().filter(s -> s.getSlot() == 1).findFirst().orElse(null);
            ShipClassWeapon second = slots.stream().filter(s -> s.getSlot() == 2).findFirst().orElse(null);
            // por id: fuera de una transacción el arma de la ranura es un proxy lazy y no se puede leer su código
            Long longWeaponId = weapons.findByCode(longWeapon).map(Weapon::getId).orElse(null);
            if (first == null || second == null || !first.getWeapon().getId().equals(longWeaponId)) {
                return;
            }
            Weapon w = first.getWeapon();
            int mounts = first.getMounts();
            first.setWeapon(second.getWeapon());
            first.setMounts(second.getMounts());
            second.setWeapon(w);
            second.setMounts(mounts);
            repo.save(first);
            repo.save(second);
        }));
    }

    /**
     * Bengalas: código, nombre y probabilidad de desviar un misil lanzado contra su grupo. La de cada caza es la que
     * tenía el caza ligero de defensa antimisil propia; los dos cazas llevan la misma. Cargador 2, recarga 0 y 2 en
     * reserva; se reponen con el reabastecimiento como las demás armas, a 1 suministro cada una.
     */
    static final String FLARES_CODE = "FLARES";

    static final String FLARES_NAME = "Bengalas";

    static final double FLARES_SELF_DEFENSE = 0.80;

    static final int FLARES_MAGAZINE = 2;

    static final int FLARES_RESERVE = 2;

    static final double FLARES_COST = 1;

    /** Tercera ranura de cada clase: arma y monturas. Las clases ya no tienen defensa antimisil propia. */
    static final Map<String, Mount> THIRD_SLOT = Map.of(
            "LIGHT_FIGHTER", new Mount("FLARES", 1),
            "HEAVY_FIGHTER", new Mount("FLARES", 1),
            "DESTROYER", new Mount("ASSAULT_CANNON", 1),
            "CRUISER", new Mount("ANTI_AIR", 1),
            "BATTLESHIP", new Mount("ANTI_AIR", 1),
            "CAPITAL", new Mount("MEDIUM_CANNON", 1),
            "SUPPORT_SHIP", new Mount("ASSAULT_CANNON", 1));

    /** Crea las bengalas y monta la tercera ranura en las clases que aún no la tienen. */
    static void ensureThirdSlot(ShipClassRepository classes, WeaponRepository weapons,
                                 ShipClassWeaponRepository loadouts) {
        if (weapons.findByCode(FLARES_CODE).isEmpty()) {
            Weapon w = new Weapon();
            w.setCode(FLARES_CODE);
            w.setName(FLARES_NAME);
            w.setDamage(0);
            w.setPenetration(0);
            w.setRangeUnits(0);
            w.setCooldownTurns(0);
            w.setInterceptable(false);
            w.setInterceptCapacity(0);
            w.setMinIntel(IntelLevel.CONTACT.threshold());
            w.setSelfDefense(FLARES_SELF_DEFENSE);
            w.setMagazineSize(FLARES_MAGAZINE);
            w.setAmmoCapacity(FLARES_RESERVE);
            w.setAmmoCost(FLARES_COST);
            weapons.save(w);
        }
        THIRD_SLOT.forEach((classCode, v) -> classes.findByCode(classCode).ifPresent(c -> {
            boolean hasThird = loadouts.findByShipClassId(c.getId()).stream().anyMatch(l -> l.getSlot() == 3);
            Weapon w = weapons.findByCode(v.weapon()).orElse(null);
            if (hasThird || w == null) {
                return;
            }
            ShipClassWeapon l = new ShipClassWeapon();
            l.setShipClass(c);
            l.setWeapon(w);
            l.setSlot(3);
            l.setMounts(v.mounts());
            loadouts.save(l);
        }));
    }

    /**
     * Cazas más evasivos (ligero 60 -> 70, pesado 45 -> 55) y un solo misil ligero por caza ligero (antes 2; el torpedo
     * del caza pesado ya era 1). Solo cambia los valores que siguen siendo los anteriores.
     */
    static void ensureFighterEvasionAndSingleMissile(ShipClassRepository classRepo, ShipClassWeaponRepository loadoutRepo,
                                                      WeaponRepository weaponRepo) {
        Long missileId = weaponRepo.findByCode("LIGHT_MISSILE").map(Weapon::getId).orElse(null);
        classRepo.findByCode("LIGHT_FIGHTER").ifPresent(c -> {
            for (ShipClassWeapon scw : loadoutRepo.findByShipClassId(c.getId())) {
                // por id: el arma es perezosa y aquí no hay sesión abierta
                if (scw.getWeapon().getId().equals(missileId) && scw.getMounts() == 2) {
                    scw.setMounts(1);
                    loadoutRepo.save(scw);
                }
            }
        });
    }
}
