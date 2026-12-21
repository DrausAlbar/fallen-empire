package com.microgames.fallenempire.battle.config.seed;

import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.config.BattleSchemaCleanup;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;

/**
 * Pasos ensure* de equilibrio que tocan a la vez clases y armas (revaluación, sistema de puntería, impacto).
 */
final class BalanceMigrations {

    private BalanceMigrations() {
    }

    /**
     * Maniobrabilidad de cada clase (valor de referencia). Agilidad = velocidad / 100 × maniobrabilidad: caza ligero 4,5,
     * pesado 3,6, destructor 1,6, crucero 0,6, nave de apoyo 0,6, capital 0,4 y acorazado 0,3.
     */
    static final Map<String, Double> CLASS_MANEUVERABILITY = Map.of(
            "LIGHT_FIGHTER", 3.0,
            "HEAVY_FIGHTER", 3.0,
            "DESTROYER",     2.0,
            "CRUISER",       1.0,
            "BATTLESHIP",    0.75,
            "CAPITAL",       0.8,
            "SUPPORT_SHIP",  1.2);

    /**
     * Revalorización de las naves: casco = 120 × Fibonacci según su papel (1, 2, 8, 13, 34 y 21), escudo según su
     * papel, su regeneración por turno, blindaje y dureza del escudo (0-100). Orden: casco, escudo, regeneración,
     * blindaje, dureza.
     */
    static final Map<String, int[]> CLASS_DEFENSE = Map.of(
            "LIGHT_FIGHTER", new int[] { 120, 40, 10, 5, 10 },
            "HEAVY_FIGHTER", new int[] { 240, 80, 16, 10, 15 },
            "DESTROYER",     new int[] { 960, 400, 80, 30, 40 },
            "CRUISER",       new int[] { 1560, 700, 100, 50, 55 },
            "BATTLESHIP",    new int[] { 4080, 1300, 120, 90, 70 },
            "CAPITAL",       new int[] { 2520, 2500, 450, 60, 90 });

    /** Daño por impacto y penetración de las armas (al principio números de Fibonacci; ajustados a mano después). */
    static final Map<String, int[]> WEAPON_DAMAGE = Map.ofEntries(
            Map.entry("AUTOCANNON",        new int[] { 22, 6 }),
            Map.entry("ANTI_AIR",          new int[] { 18, 6 }),
            Map.entry("ASSAULT_CANNON",    new int[] { 33, 10 }),
            Map.entry("LIGHT_MISSILE",     new int[] { 80, 40 }),
            Map.entry("HEAVY_MISSILE",     new int[] { 90, 60 }),
            Map.entry("MEDIUM_CANNON",     new int[] { 45, 25 }),
            Map.entry("SECONDARY_BATTERY", new int[] { 80, 50 }),
            Map.entry("HEAVY_CANNON",      new int[] { 120, 40 }),
            Map.entry("HEAVY_BATTERY",     new int[] { 300, 120 }),
            Map.entry("TORPEDO",           new int[] { 150, 90 }),
            Map.entry("MAIN_BATTERY",      new int[] { 200, 90 }));

    /**
     * Aplica CLASS_DEFENSE y WEAPON_DAMAGE. Se aplica una vez: mientras alguna clase no tenga dureza de escudo (la
     * columna nueva nace a 0), así no pisa ajustes posteriores hechos en la BD.
     */
    static void ensureRevaluation(ShipClassRepository classes, WeaponRepository weapons) {
        List<ShipClass> all = classes.findAll();
        if (all.stream().noneMatch(c -> c.getShieldHardness() <= 0)) {
            return;
        }
        for (ShipClass c : all) {
            int[] v = CLASS_DEFENSE.get(c.getCode());
            if (v == null) {
                continue;
            }
            c.setHull(v[0]);
            c.setShield(v[1]);
            c.setShieldRegen(v[2]);
            c.setArmor(v[3]);
            c.setShieldHardness(v[4]);
            classes.save(c);
        }
        for (Weapon w : weapons.findAll()) {
            int[] v = WEAPON_DAMAGE.get(w.getCode());
            if (v == null) {
                continue;
            }
            w.setDamage(v[0]);
            w.setPenetration(v[1]);
            weapons.save(w);
        }
        weapons.findByCode("TORPEDO").ifPresent(w -> {
            w.setRangeUnits(BattleSchemaCleanup.unitsForZones(1));
            weapons.save(w);
        });
    }

    /**
     * Sistema de puntería nuevo: perfil de disparo de cada arma (WeaponMigrations.WEAPON_PROFILES) y maniobrabilidad de cada clase
     * (CLASS_MANEUVERABILITY). Se aplica una vez, a las armas sin giro y a las clases sin maniobrabilidad (las columnas
     * nacen a 0).
     */
    static void ensureAimSystem(ShipClassRepository classes, WeaponRepository weapons) {
        for (Weapon w : weapons.findAll()) {
            if (w.getProjectileSpeed() <= 0 && w.getResolution() <= 0 && WeaponMigrations.WEAPON_PROFILES.containsKey(w.getCode())) {
                WeaponMigrations.applyProfile(w);
                weapons.save(w);
            }
        }
        for (ShipClass c : classes.findAll()) {
            Double m = CLASS_MANEUVERABILITY.get(c.getCode());
            if (c.getManeuverability() <= 0 && m != null) {
                c.setManeuverability(m);
                classes.save(c);
            }
        }
    }

    /**
     * Reequilibrio con el escudo, la dureza y el blindaje nuevos (tabla de equilibrio al 100 % con el crucero de
     * referencia): casco, escudo y regeneración de cada clase { antes, después } y daño de cada arma. Solo cambia los
     * valores que siguen siendo los de antes; el crucero, sus armas y el torpedo no cambian.
     */
    static final Map<String, int[][]> IMPACT_REBALANCE_CLASSES = Map.of(
            "HEAVY_FIGHTER", new int[][] { { 1100, 35, 17 }, { 840, 90, 13 } },
            "DESTROYER",     new int[][] { { 2800, 1200, 160 }, { 3500, 1500, 200 } },
            "SUPPORT_SHIP",  new int[][] { { 16000, 9200, 1100 }, { 21000, 12000, 1400 } },
            "BATTLESHIP",    new int[][] { { 45000, 17000, 580 }, { 57000, 22000, 740 } },
            "CAPITAL",       new int[][] { { 24000, 29000, 1600 }, { 34000, 41000, 2300 } });

    static final Map<String, double[]> IMPACT_REBALANCE_WEAPONS = Map.of(
            "AUTOCANNON",        new double[] { 13, 18 },
            "LIGHT_MISSILE",     new double[] { 65, 90 },
            "ASSAULT_CANNON",    new double[] { 77, 130 },
            "ANTI_AIR",          new double[] { 20, 21 },
            "HEAVY_CANNON",      new double[] { 300, 320 },
            "SECONDARY_BATTERY", new double[] { 310, 270 },
            "MAIN_BATTERY",      new double[] { 1900, 1600 },
            "HEAVY_BATTERY",     new double[] { 1200, 1500 });

    static void ensureImpactRebalance(ShipClassRepository classRepo, WeaponRepository weaponRepo) {
        for (ShipClass c : classRepo.findAll()) {
            int[][] v = IMPACT_REBALANCE_CLASSES.get(c.getCode());
            if (v != null && c.getHull() == v[0][0] && c.getShield() == v[0][1] && c.getShieldRegen() == v[0][2]) {
                c.setHull(v[1][0]);
                c.setShield(v[1][1]);
                c.setShieldRegen(v[1][2]);
                classRepo.save(c);
            }
        }
        for (Weapon w : weaponRepo.findAll()) {
            double[] v = IMPACT_REBALANCE_WEAPONS.get(w.getCode());
            if (v != null && Math.abs(w.getDamage() - v[0]) < 1e-9) {
                w.setDamage(v[1]);
                weaponRepo.save(w);
            }
        }
    }
}
