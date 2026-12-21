package com.microgames.fallenempire.battle.config.seed;

import java.util.Map;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;

/**
 * Pasos ensure* de las clases de nave: tamaños, vida, escudos, firmas, maniobrabilidad, valor y papel.
 */
final class ShipClassMigrations {

    private ShipClassMigrations() {
    }

    /**
     * Vida con el daño nuevo: { casco, escudo, regeneración } anteriores y nuevos. Con menos monturas y el daño nuevo
     * el crucero hace la mitad de daño por turno, así que la vida baja en proporción (casco, escudo y regeneración por
     * igual) para que las naves tarden lo mismo en caer, y cada clase queda en su vida efectiva objetivo de la tabla de
     * valor (el caza ligero, algo por encima). La nave de apoyo no cambia. Solo si siguen los valores anteriores.
     */
    static final Map<String, int[]> LIFE_FOR_NEW_DAMAGE = Map.of(
            "LIGHT_FIGHTER", new int[] { 120, 40, 8, 60, 20, 4 },
            "HEAVY_FIGHTER", new int[] { 240, 80, 12, 110, 35, 5 },
            "DESTROYER",     new int[] { 960, 400, 60, 430, 180, 25 },
            "CRUISER",       new int[] { 1560, 700, 75, 800, 360, 40 },
            "BATTLESHIP",    new int[] { 6800, 2600, 90, 3500, 1350, 45 },
            "CAPITAL",       new int[] { 5000, 6000, 340, 2600, 3100, 175 });

    static void ensureLifeForNewDamage(ShipClassRepository classes) {
        LIFE_FOR_NEW_DAMAGE.forEach((code, v) -> classes.findByCode(code).ifPresent(c -> {
            boolean changed = false;
            if (c.getHull() == v[0]) {
                c.setHull(v[3]);
                changed = true;
            }
            if (c.getShield() == v[1]) {
                c.setShield(v[4]);
                changed = true;
            }
            if (c.getShieldRegen() == v[2]) {
                c.setShieldRegen(v[5]);
                changed = true;
            }
            if (changed) {
                classes.save(c);
            }
        }));
    }

    /** Firma de cada clase: { anterior, nueva }. */
    static final Map<String, int[]> SIGNATURE_REBALANCE = Map.of(
            "LIGHT_FIGHTER", new int[] { 10, 6 },
            "HEAVY_FIGHTER", new int[] { 15, 12 },
            "DESTROYER",     new int[] { 30, 25 },
            "CRUISER",       new int[] { 50, 40 },
            "CAPITAL",       new int[] { 80, 150 },
            "SUPPORT_SHIP",  new int[] { 18, 80 });

    /**
     * Firmas nuevas (caza ligero 6, pesado 12, destructor 25, crucero 40, acorazado 100, capital 150 y nave de apoyo
     * 80). Solo cambia los valores que siguen siendo los anteriores.
     */
    static void ensureSignatures(ShipClassRepository classes) {
        SIGNATURE_REBALANCE.forEach((code, v) -> classes.findByCode(code).ifPresent(c -> {
            if (c.getSignature() == v[0]) {
                c.setSignature(v[1]);
                classes.save(c);
            }
        }));
    }

    /** Vida de las naves grandes: { casco anterior, casco nuevo, escudo anterior, escudo nuevo } por nave. */
    static final Map<String, int[]> BIG_SHIPS_LIFE = Map.of(
            "BATTLESHIP", new int[] { 4080, 6800, 1300, 2600 },
            "CAPITAL",    new int[] { 2520, 5000, 2500, 6000 });

    /**
     * Más vida para el acorazado y la capital, que se quedaban cortos para su valor (firma^0,8 repartida por su rol,
     * en la herramienta de administración): acorazado casco 6800 y escudo 2600, capital casco 5000 y escudo 6000.
     * Solo cambia los valores que siguen siendo los anteriores.
     */
    static void ensureBigShipsLife(ShipClassRepository classes) {
        BIG_SHIPS_LIFE.forEach((code, v) -> classes.findByCode(code).ifPresent(c -> {
            boolean changed = false;
            if (c.getHull() == v[0]) {
                c.setHull(v[1]);
                changed = true;
            }
            if (c.getShield() == v[2]) {
                c.setShield(v[3]);
                changed = true;
            }
            if (changed) {
                classes.save(c);
            }
        }));
    }

    /**
     * Caza ligero menos resistente para su valor (quedaba al 242 % de su vida efectiva objetivo): firma 6 -> 8 (le
     * aciertan más las armas medianas y se le ve algo más) y maniobrabilidad 4 -> 3 (agilidad 4,5). Queda al 140 %.
     * Solo cambia los valores que siguen siendo los anteriores.
     */
    static void ensureLightFighterValue(ShipClassRepository classes) {
        classes.findByCode("LIGHT_FIGHTER").ifPresent(c -> {
            boolean changed = false;
            if (c.getSignature() == 6) {
                c.setSignature(8);
                changed = true;
            }
            if (Math.abs(c.getManeuverability() - 4.0) < 1e-9) {
                c.setManeuverability(3.0);
                changed = true;
            }
            if (changed) {
                classes.save(c);
            }
        });
    }

    /** Maniobrabilidad de las naves pequeñas: { anterior, nueva }. Esquivan más que las grandes. */
    static final Map<String, double[]> SMALL_SHIP_MANEUVERABILITY = Map.of(
            "LIGHT_FIGHTER", new double[] { 3.0, 5.0 },
            "HEAVY_FIGHTER", new double[] { 3.0, 4.0 },
            "DESTROYER",     new double[] { 2.0, 3.0 });

    /** Sube la maniobrabilidad de cazas y destructores; solo si siguen con el valor anterior (no pisa la herramienta). */
    static void ensureSmallShipManeuverability(ShipClassRepository classes) {
        SMALL_SHIP_MANEUVERABILITY.forEach((code, v) -> classes.findByCode(code).ifPresent(c -> {
            if (Math.abs(c.getManeuverability() - v[0]) < 1e-9) {
                c.setManeuverability(v[1]);
                classes.save(c);
            }
        }));
    }

    /** Rol del crucero: nave de línea (antes "Línea: artillería", por el arma retirada). */
    static final String CRUISER_ROLE = "Línea";

    static final String OLD_CRUISER_ROLE = "Línea: artillería";

    /** Rol de cada clase y reparto de su valor: { ataque, resistencia, utilidad } en %. */
    record ShipRole(String label, int offense, int defense, int utility) {
    }

    static final Map<String, ShipRole> SHIP_ROLES = Map.of(
            "LIGHT_FIGHTER", new ShipRole("Explorador: sensores, agilidad y reconocimiento", 45, 20, 35),
            "HEAVY_FIGHTER", new ShipRole("Ataque rápido", 60, 25, 15),
            "DESTROYER",     new ShipRole("Escolta antimisil", 40, 35, 25),
            "CRUISER",       new ShipRole(CRUISER_ROLE, 55, 35, 10),
            "SUPPORT_SHIP",  new ShipRole("Reparación", 5, 45, 50),
            "BATTLESHIP",    new ShipRole("Aguante", 40, 55, 5),
            "CAPITAL",       new ShipRole("Mando", 25, 50, 25));

    /**
     * Rol de cada clase y su reparto (ataque, resistencia y utilidad), solo en las clases sin rol todavía. El valor lo
     * calcula ShipValue (firma, velocidad y maniobrabilidad) al sincronizar los componentes.
     */
    static void ensureShipValues(ShipClassRepository classes) {
        for (ShipClass c : classes.findAll()) {
            ShipRole r = SHIP_ROLES.get(c.getCode());
            if (c.getRole() != null || r == null) {
                continue;
            }
            c.setRole(r.label());
            c.setOffenseShare(r.offense());
            c.setDefenseShare(r.defense());
            c.setUtilityShare(r.utility());
            classes.save(c);
        }
    }

    /** El crucero deja de llamarse "Línea: artillería". Solo si conserva ese rol. */
    static void ensureCruiserRole(ShipClassRepository classes) {
        classes.findByCode("CRUISER").filter(c -> OLD_CRUISER_ROLE.equals(c.getRole())).ifPresent(c -> {
            c.setRole(CRUISER_ROLE);
            classes.save(c);
        });
    }

    /** Prioridad como blanco de cada clase (naves de apoyo y capital), solo en las que siguen sin valor (0). */
    static final Map<String, Double> TARGET_PRIORITIES = Map.of("SUPPORT_SHIP", 1.5, "CAPITAL", 1.5);

    static void ensureTargetPriorities(ShipClassRepository repo) {
        for (ShipClass c : repo.findAll()) {
            if (c.getTargetPriority() <= 0) {
                c.setTargetPriority(TARGET_PRIORITIES.getOrDefault(c.getCode(), 1.0));
                repo.save(c);
            }
        }
    }

    /** Regeneración de escudo por nave: { anterior, nueva } (un 25 % menos, redondeado). */
    static final Map<String, int[]> SHIELD_REGEN_CUT = Map.of(
            "LIGHT_FIGHTER", new int[] { 10, 8 },
            "HEAVY_FIGHTER", new int[] { 16, 12 },
            "DESTROYER",     new int[] { 80, 60 },
            "CRUISER",       new int[] { 100, 75 },
            "BATTLESHIP",    new int[] { 120, 90 },
            "CAPITAL",       new int[] { 450, 340 },
            "SUPPORT_SHIP",  new int[] { 140, 105 });

    /**
     * Menos regeneración de escudo en todas las clases (SHIELD_REGEN_CUT) y más defensa antimisil para el caza ligero
     * (60 % -> 70 %). Solo cambia los valores que siguen siendo los anteriores.
     */
    static void ensureLowerShieldRegenAndFighterMissileDefense(ShipClassRepository repo) {
        SHIELD_REGEN_CUT.forEach((code, v) -> repo.findByCode(code).ifPresent(c -> {
            if (c.getShieldRegen() == v[0]) {
                c.setShieldRegen(v[1]);
                repo.save(c);
            }
        }));
    }

    /** Tamaño de cada clase (lo que se ve con poca información y cuánto se pierde de ella al retroceder). */
    static void ensureShipSizes(ShipClassRepository repo) {
        Map<String, ShipSize> sizes = Map.of(
                "LIGHT_FIGHTER", ShipSize.SMALL,
                "HEAVY_FIGHTER", ShipSize.SMALL,
                "DESTROYER", ShipSize.MEDIUM,
                "CRUISER", ShipSize.MEDIUM,
                "BATTLESHIP", ShipSize.LARGE,
                "CAPITAL", ShipSize.LARGE);
        sizes.forEach((code, size) -> repo.findByCode(code).ifPresent(c -> {
            if (c.getSize() != size) {
                c.setSize(size);
                repo.save(c);
            }
        }));
    }

    /** Escudos más pequeños y con menos regeneración: { escudo anterior, nuevo, regeneración anterior, nueva }. */
    static final Map<String, int[]> SHIELD_NERF = Map.of(
            "LIGHT_FIGHTER", new int[] { 60, 40, 15, 10 },
            "HEAVY_FIGHTER", new int[] { 120, 80, 24, 16 },
            "DESTROYER",     new int[] { 600, 400, 120, 80 },
            "CRUISER",       new int[] { 1000, 700, 150, 100 },
            "BATTLESHIP",    new int[] { 1800, 1300, 180, 120 },
            "CAPITAL",       new int[] { 3600, 2500, 720, 450 });

    /** Aplica SHIELD_NERF solo a los valores que siguen siendo los anteriores (no pisa ajustes hechos en la BD). */
    static void ensureShieldNerf(ShipClassRepository repo) {
        SHIELD_NERF.forEach((code, v) -> repo.findByCode(code).ifPresent(c -> {
            boolean changed = false;
            if (c.getShield() == v[0]) {
                c.setShield(v[1]);
                changed = true;
            }
            if (c.getShieldRegen() == v[2]) {
                c.setShieldRegen(v[3]);
                changed = true;
            }
            if (changed) {
                repo.save(c);
            }
        }));
    }
}
