package com.microgames.fallenempire.battle.config.seed;

import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.config.BattleSchemaCleanup;
import com.microgames.fallenempire.battle.entities.EmissionType;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;

/**
 * Pasos ensure* de las armas: perfiles de puntería, daño, munición, misiles, fijación, emisión y armas retiradas.
 */
final class WeaponMigrations {

    private WeaponMigrations() {
    }

    /**
     * Perfil de disparo de cada arma (valores de referencia del sistema de puntería): resolución (firma del blanco
     * contra la que acierta el 75 %), velocidad del proyectil, seguimiento, giro, umbral de fijación y alcance máximo.
     * La distancia ideal sale de los tres del medio: √(velocidad × seguimiento / giro) - 1 zonas. Las ligeras:
     * resolución baja, proyectil rápido y mucho giro (mejores en su zona). Las pesadas: resolución alta, proyectil
     * lento, seguimiento alto y poco giro (mejores a 2-3 zonas). Los misiles no usan la puntería (los para la defensa).
     */
    static final Map<String, double[]> WEAPON_PROFILES = Map.ofEntries(
            //                                          resolución, proyectil, seguimiento, giro, fijación, alcance
            Map.entry("AUTOCANNON",        new double[] { 6,  10,  2,  20,  0.3, 1 }),
            Map.entry("ANTI_AIR",          new double[] { 6,  12,  2,  24,  0.3, 1 }),
            Map.entry("ASSAULT_CANNON",    new double[] { 12, 8,   2,  16,  0.4, 1 }),
            Map.entry("LIGHT_MISSILE",     new double[] { 25, 5,   10, 5,   0.6, 2 }),
            Map.entry("HEAVY_MISSILE",     new double[] { 32, 4.5, 10, 4.5, 0.7, 2 }),
            Map.entry("TORPEDO",           new double[] { 40, 4,   10, 4,   0.8, 1 }),
            Map.entry("HEAVY_CANNON",      new double[] { 25, 5,   2,  2.5, 0.8, 2 }),
            Map.entry("MEDIUM_CANNON",     new double[] { 25, 6,   2,  3,   0.7, 2 }),
            Map.entry("SECONDARY_BATTERY", new double[] { 15, 6,   2,  3,   0.5, 2 }),
            Map.entry("MAIN_BATTERY",      new double[] { 80, 2,   8,  1,   1.0, 4 }),
            Map.entry("HEAVY_BATTERY",     new double[] { 60, 2,   4.5, 1,  1.0, 4 }));

    /** Prioridad de objetivo de cada arma: el tamaño de blanco que prefiere. */
    static final Map<String, ShipSize> WEAPON_PREFERRED_SIZES = Map.ofEntries(
            Map.entry("AUTOCANNON", ShipSize.SMALL),
            Map.entry("LIGHT_MISSILE", ShipSize.MEDIUM),
            Map.entry("ASSAULT_CANNON", ShipSize.SMALL),
            Map.entry("HEAVY_MISSILE", ShipSize.LARGE),
            Map.entry("TORPEDO", ShipSize.LARGE),
            Map.entry("ANTI_AIR", ShipSize.SMALL),
            Map.entry("HEAVY_CANNON", ShipSize.MEDIUM),
            Map.entry("MEDIUM_CANNON", ShipSize.MEDIUM),
            Map.entry("SECONDARY_BATTERY", ShipSize.SMALL),
            Map.entry("MAIN_BATTERY", ShipSize.LARGE),
            Map.entry("HEAVY_BATTERY", ShipSize.LARGE));

    /** Daño y penetración anteriores de cada arma (los nuevos están en BalanceMigrations.WEAPON_DAMAGE): { daño, penetración }. */
    static final Map<String, int[]> PREVIOUS_WEAPON_DAMAGE = Map.ofEntries(
            Map.entry("AUTOCANNON",        new int[] { 21, 4 }),
            Map.entry("ANTI_AIR",          new int[] { 21, 5 }),
            Map.entry("ASSAULT_CANNON",    new int[] { 34, 10 }),
            Map.entry("LIGHT_MISSILE",     new int[] { 89, 30 }),
            Map.entry("MEDIUM_CANNON",     new int[] { 55, 25 }),
            Map.entry("SECONDARY_BATTERY", new int[] { 55, 25 }),
            Map.entry("HEAVY_CANNON",      new int[] { 144, 40 }),
            Map.entry("HEAVY_BATTERY",     new int[] { 233, 70 }),
            Map.entry("TORPEDO",           new int[] { 377, 90 }),
            Map.entry("MAIN_BATTERY",      new int[] { 610, 120 }));

    /**
     * Daño y penetración nuevos de las armas (BalanceMigrations.WEAPON_DAMAGE), solo en las que siguen con los anteriores; y el misil
     * pesado, un arma nueva que aún no lleva ninguna clase (recarga 2, alcance 2, interceptable).
     */
    static void ensureWeaponDamageRebalance(WeaponRepository repo) {
        PREVIOUS_WEAPON_DAMAGE.forEach((code, old) -> repo.findByCode(code).ifPresent(w -> {
            int[] v = BalanceMigrations.WEAPON_DAMAGE.get(code);
            if (v != null && Math.round(w.getDamage()) == old[0] && Math.round(w.getPenetration()) == old[1]) {
                w.setDamage(v[0]);
                w.setPenetration(v[1]);
                repo.save(w);
            }
        }));
        if (repo.findByCode("HEAVY_MISSILE").isEmpty()) {
            int[] v = BalanceMigrations.WEAPON_DAMAGE.get("HEAVY_MISSILE");
            CatalogBaseline.weapon(repo, "HEAVY_MISSILE", "Misil pesado", v[0], v[1], 2, 2, true, 1, 0);
            repo.findByCode("HEAVY_MISSILE").ifPresent(w -> {
                applyEmission(w);
                repo.save(w);
            });
        }
    }

    /** Coste de reponer 1 munición, por arma: ligeras 1, medianas 2, pesadas 4, misiles y torpedos 5, bahía 2. */
    static final Map<String, Double> AMMO_COSTS = Map.ofEntries(
            Map.entry("AUTOCANNON", 1.0), Map.entry("ASSAULT_CANNON", 1.0), Map.entry("ANTI_AIR", 1.0),
            Map.entry("MEDIUM_CANNON", 2.0), Map.entry("SECONDARY_BATTERY", 2.0), Map.entry("HEAVY_CANNON", 2.0),
            Map.entry("LIGHT_MISSILE", 5.0), Map.entry("HEAVY_MISSILE", 5.0), Map.entry("TORPEDO", 5.0),
            Map.entry("SERVICE_BAY", 2.0));

    /** Pone el coste de la munición a las armas que siguen con el valor por defecto (1). */
    static void ensureAmmoCosts(WeaponRepository repo) {
        AMMO_COSTS.forEach((code, cost) -> repo.findByCode(code)
                .filter(w -> w.getAmmoCost() == 1.0 && cost != 1.0)
                .ifPresent(w -> {
                    w.setAmmoCost(cost);
                    repo.save(w);
                }));
    }

    /**
     * Velocidad de los misiles frente a las defensas (PROVISIONAL; referencia 100 = el torpedo): { código, velocidad }.
     * El misil ligero es más difícil de derribar (×0,67) y el torpedo, la referencia. Solo si aún no tienen.
     */
    static final List<Object[]> MISSILE_SPEEDS = List.of(
            new Object[] { "LIGHT_MISSILE", 150.0 },
            new Object[] { "HEAVY_MISSILE", 125.0 },
            new Object[] { "TORPEDO", 100.0 });

    static void ensureMissileSpeeds(WeaponRepository repo) {
        for (Object[] m : MISSILE_SPEEDS) {
            repo.findByCode((String) m[0]).filter(w -> w.getMissileSpeed() <= 0).ifPresent(w -> {
                w.setMissileSpeed((Double) m[1]);
                repo.save(w);
            });
        }
    }

    /**
     * Intercepción por vuelo simulado (CombatFormulas.interceptAttempts): la velocidad del misil pasa a unidades del
     * eje por tick, como la de las naves. { código, velocidad anterior, nueva }. Solo si sigue con la anterior.
     */
    static final List<Object[]> FLIGHT_MISSILE_SPEEDS = List.of(
            new Object[] { "LIGHT_MISSILE", 150.0, 340.0 },
            new Object[] { "HEAVY_MISSILE", 125.0, 300.0 },
            new Object[] { "TORPEDO", 100.0, 250.0 });

    static void ensureFlightMissileSpeeds(WeaponRepository repo) {
        for (Object[] m : FLIGHT_MISSILE_SPEEDS) {
            double from = (Double) m[1];
            repo.findByCode((String) m[0]).filter(w -> Math.abs(w.getMissileSpeed() - from) < 1e-9).ifPresent(w -> {
                w.setMissileSpeed((Double) m[2]);
                repo.save(w);
            });
        }
    }

    /**
     * Reservas de munición para batallas por ticks (PROVISIONAL): { código, reserva anterior, nueva }. Los cazas
     * pesados, poca; los ligeros, media; las naves grandes, mucha. Solo si siguen con la anterior.
     */
    static final List<Object[]> AMMO_RESERVES = List.of(
            new Object[] { "AUTOCANNON", 24, 120 },
            new Object[] { "LIGHT_MISSILE", 4, 12 },
            new Object[] { "ASSAULT_CANNON", 24, 72 },
            new Object[] { "TORPEDO", 1, 2 },
            new Object[] { "ANTI_AIR", 96, 480 },
            new Object[] { "HEAVY_CANNON", 36, 360 },
            new Object[] { "MEDIUM_CANNON", 100, 1000 },
            new Object[] { "SECONDARY_BATTERY", 100, 1000 },
            new Object[] { "MAIN_BATTERY", 100, 1000 },
            new Object[] { "HEAVY_BATTERY", 100, 1000 },
            new Object[] { "SERVICE_BAY", 100, 1000 });

    /**
     * Esquive nuevo (velocidad del proyectil para lejos, seguimiento para cerca; el giro se quitó): { código, proyectil
     * anterior, seguimiento anterior, proyectil, seguimiento }. La distancia ideal es √(proyectil / seguimiento) - 1
     * pasos y cada arma acierta ~85 % de esquive a su blanco preferido a crucero en ella. Solo si siguen los anteriores.
     */
    static final Object[][] DODGE_PROFILES = {
            { "AUTOCANNON", 20.0, 2.0, 40.0, 40.0 },          // pegado, contra cazas
            { "ANTI_AIR", 20.0, 2.0, 40.0, 40.0 },
            { "ASSAULT_CANNON", 8.0, 2.0, 6.0, 6.0 },         // pegado, contra medianas
            { "MEDIUM_CANNON", 6.0, 2.0, 12.0, 3.0 },         // ~330 u
            { "SECONDARY_BATTERY", 6.0, 2.0, 12.0, 3.0 },
            { "HEAVY_CANNON", 4.0, 2.0, 18.0, 2.0 },          // ~670 u
            { "MAIN_BATTERY", 3.0, 8.0, 5.2, 0.22 },          // ~1290 u
            { "HEAVY_BATTERY", 2.0, 4.5, 3.3, 0.35 } };       // ~690 u

    /**
     * Firma mínima de cada arma: la firma de detección de un grupo normal de su blanco preferido (la flota de prueba:
     * 40 cazas ligeros 276, 8 destructores 3340, 5 cruceros 5280, capital 11700, 3 acorazados 19700), así que ×1 es lo
     * normal. Solo si sigue a 0 o igual a su resolución (el primer valor sembrado).
     */
    static final Map<String, Double> MIN_SIGNATURES = Map.of(
            "AUTOCANNON", 280.0, "ANTI_AIR", 280.0,
            "ASSAULT_CANNON", 3300.0, "MEDIUM_CANNON", 3300.0, "SECONDARY_BATTERY", 3300.0, "HEAVY_CANNON", 3300.0,
            "MAIN_BATTERY", 12000.0, "HEAVY_BATTERY", 12000.0);

    /** Perfil de esquive nuevo (DODGE_PROFILES) y firma mínima de cada arma (MIN_SIGNATURES). */
    static void ensureDodgeProfiles(WeaponRepository repo) {
        for (Object[] p : DODGE_PROFILES) {
            repo.findByCode((String) p[0]).ifPresent(w -> {
                if (Math.abs(w.getProjectileSpeed() - (double) p[1]) < 1e-9
                        && Math.abs(w.getTrackingSpeed() - (double) p[2]) < 1e-9) {
                    w.setProjectileSpeed((double) p[3]);
                    w.setTrackingSpeed((double) p[4]);
                    repo.save(w);
                }
            });
        }
        for (Weapon w : repo.findAll()) {
            boolean unset = w.getMinSignature() <= 0 || Math.abs(w.getMinSignature() - w.getResolution()) < 1e-9;
            if (unset && w.getResolution() > 0 && !w.isInterceptable()) {
                double value = MIN_SIGNATURES.getOrDefault(w.getCode(), w.getResolution());
                if (Math.abs(w.getMinSignature() - value) > 1e-9) {
                    w.setMinSignature(value);
                    repo.save(w);
                }
            }
        }
    }

    static void ensureAmmoReserves(WeaponRepository repo) {
        for (Object[] r : AMMO_RESERVES) {
            repo.findByCode((String) r[0]).filter(w -> w.getAmmoCapacity() == (Integer) r[1])
                    .ifPresent(w -> {
                        w.setAmmoCapacity((Integer) r[2]);
                        repo.save(w);
                    });
        }
    }

    /**
     * Fijación propia de misiles y torpedos (PROVISIONAL): { código, ticks de fijación, umbral de pista }. Solo si aún
     * no tienen; el umbral, solo si sigue por encima de 1 (antes no hacía nada por encima de 1).
     */
    static final List<Object[]> WEAPON_LOCKS = List.of(
            new Object[] { "LIGHT_MISSILE", 3.0, 0.5 },
            new Object[] { "HEAVY_MISSILE", 5.0, 0.7 },
            new Object[] { "TORPEDO", 6.0, 0.7 });

    static void ensureWeaponLocks(WeaponRepository repo) {
        for (Object[] l : WEAPON_LOCKS) {
            repo.findByCode((String) l[0]).ifPresent(w -> {
                boolean changed = false;
                if (w.getLockTicks() <= 0) {
                    w.setLockTicks((Double) l[1]);
                    changed = true;
                }
                if (w.getLockThreshold() > 1) {
                    w.setLockThreshold((Double) l[2]);
                    changed = true;
                }
                if (changed) {
                    repo.save(w);
                }
            });
        }
    }

    /**
     * Nombre y recarga (turnos de espera entre disparos) de cada arma. Las de corta distancia de los cazas y el
     * antiaéreo disparan cada turno; las de corta de las naves grandes, cada 2; las de distancia más pesadas, cada 4.
     */
    static final Map<String, Object[]> WEAPON_NAMES_AND_COOLDOWNS = Map.ofEntries(
            Map.entry("AUTOCANNON",        new Object[] { "Autocañón", 0 }),
            Map.entry("ASSAULT_CANNON",    new Object[] { "Cañón de asalto", 0 }),
            Map.entry("ANTI_AIR",          new Object[] { "Antiaéreo", 0 }),
            Map.entry("MEDIUM_CANNON",     new Object[] { "Cañón medio", 1 }),
            Map.entry("SECONDARY_BATTERY", new Object[] { "Batería secundaria", 1 }),
            Map.entry("LIGHT_MISSILE",     new Object[] { "Misil ligero", 2 }),
            Map.entry("TORPEDO",     new Object[] { "Torpedo", 3 }),
            Map.entry("HEAVY_CANNON",  new Object[] { "Cañón pesado", 1 }),
            Map.entry("MAIN_BATTERY", new Object[] { "Batería principal", 3 }),
            Map.entry("HEAVY_BATTERY",    new Object[] { "Batería pesada", 1 }));

    /**
     * Aplica WEAPON_NAMES_AND_COOLDOWNS. Se aplica una vez: mientras algún arma conserve un nombre distinto del de la
     * tabla (los nombres antiguos), así no pisa recargas ajustadas después en la BD.
     */
    static void ensureWeaponNamesAndCooldowns(WeaponRepository repo) {
        List<Weapon> all = repo.findAll();
        boolean pending = all.stream().anyMatch(w -> WEAPON_NAMES_AND_COOLDOWNS.containsKey(w.getCode())
                && !WEAPON_NAMES_AND_COOLDOWNS.get(w.getCode())[0].equals(w.getName()));
        if (!pending) {
            return;
        }
        for (Weapon w : all) {
            Object[] row = WEAPON_NAMES_AND_COOLDOWNS.get(w.getCode());
            if (row == null) {
                continue;
            }
            w.setName((String) row[0]);
            w.setCooldownTurns((Integer) row[1]);
            repo.save(w);
        }
    }

    /** Perfil de disparo de las armas existentes. Solo una vez (mientras la resolución siga a 0, el valor de la BD). */
    static void ensureWeaponProfiles(WeaponRepository repo) {
        for (Weapon w : repo.findAll()) {
            if (w.getResolution() <= 0 && WEAPON_PROFILES.containsKey(w.getCode())) {
                applyProfile(w);
                repo.save(w);
            }
        }
    }

    static void applyProfile(Weapon w) {
        double[] p = WEAPON_PROFILES.get(w.getCode());
        if (p == null) {
            return;
        }
        w.setResolution(p[0]);
        w.setProjectileSpeed(p[1]);
        w.setTrackingSpeed(p[2]);
        w.setLockThreshold(p[4]);
        w.setRangeUnits(BattleSchemaCleanup.unitsForZones((int) p[5]));
        w.setPreferredSize(WEAPON_PREFERRED_SIZES.get(w.getCode()));
    }

    /**
     * Emisión por disparo de cada arma y su canal (docs/diseno-sensores.md): más grande el arma, más emite. Los cañones
     * y torpedos son térmicos; el antiaéreo (radar de tiro) y los misiles (guiado), electrónicos. Bengalas y bahías, 0.
     */
    static final Map<String, Object[]> WEAPON_EMISSION = Map.ofEntries(
            Map.entry("ANTI_AIR",          new Object[] { 50.0, EmissionType.ELECTRONIC }),
            Map.entry("AUTOCANNON",        new Object[] { 50.0, EmissionType.THERMAL }),
            Map.entry("ASSAULT_CANNON",    new Object[] { 100.0, EmissionType.THERMAL }),
            Map.entry("MEDIUM_CANNON",     new Object[] { 150.0, EmissionType.THERMAL }),
            Map.entry("SECONDARY_BATTERY", new Object[] { 150.0, EmissionType.THERMAL }),
            Map.entry("HEAVY_CANNON",      new Object[] { 200.0, EmissionType.THERMAL }),
            Map.entry("LIGHT_MISSILE",     new Object[] { 150.0, EmissionType.ELECTRONIC }),
            Map.entry("HEAVY_MISSILE",     new Object[] { 250.0, EmissionType.ELECTRONIC }),
            Map.entry("TORPEDO",           new Object[] { 300.0, EmissionType.THERMAL }),
            Map.entry("HEAVY_BATTERY",     new Object[] { 500.0, EmissionType.THERMAL }),
            Map.entry("MAIN_BATTERY",      new Object[] { 600.0, EmissionType.THERMAL }));

    /** Armas retiradas del catálogo: se borran de la BD si ninguna clase las lleva montadas. */
    static final List<String> REMOVED_WEAPONS = List.of("FLARES_HEAVY", "ARTILLERY");

    /** Borra las armas de REMOVED_WEAPONS que sigan en la BD y no estén montadas (por id: sin sesión abierta). */
    static void ensureRemovedWeapons(WeaponRepository weapons, ShipClassWeaponRepository loadouts) {
        for (String code : REMOVED_WEAPONS) {
            weapons.findByCode(code).ifPresent(w -> {
                boolean mounted = loadouts.findAll().stream().anyMatch(l -> l.getWeapon().getId().equals(w.getId()));
                if (!mounted) {
                    weapons.delete(w);
                }
            });
        }
    }

    /** Emisión y canal de WEAPON_EMISSION, si el arma está en la tabla. */
    static void applyEmission(Weapon w) {
        Object[] v = WEAPON_EMISSION.get(w.getCode());
        if (v != null) {
            w.setEmission((Double) v[0]);
            w.setEmissionType((EmissionType) v[1]);
        }
    }

    /**
     * Aplica WEAPON_EMISSION una vez (sustituye a la delación por disparo y su tope): mientras ningún arma tenga
     * emisión.
     */
    static void ensureWeaponEmission(WeaponRepository repo) {
        List<Weapon> all = repo.findAll();
        if (all.stream().anyMatch(w -> w.getEmission() > 0)) {
            return;
        }
        for (Weapon w : all) {
            if (WEAPON_EMISSION.containsKey(w.getCode())) {
                applyEmission(w);
                repo.save(w);
            }
        }
    }
}
