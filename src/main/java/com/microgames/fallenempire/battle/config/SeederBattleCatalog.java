package com.microgames.fallenempire.battle.config;

import java.util.List;
import java.util.Map;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.context.annotation.Configuration;

import com.microgames.fallenempire.battle.entities.BattleSettings;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.ModifierOperation;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.MovementMode;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.WaveType;
import com.microgames.fallenempire.battle.entities.OrderTypeModifier;
import com.microgames.fallenempire.battle.entities.ShipClassEquipment;
import com.microgames.fallenempire.battle.entities.SensorType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.StrategyType;
import com.microgames.fallenempire.battle.entities.StrategyTypeModifier;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.BattleSettingsRepository;
import com.microgames.fallenempire.battle.repository.BattleZoneRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeModifierRepository;
import com.microgames.fallenempire.battle.repository.StrategyTypeModifierRepository;
import com.microgames.fallenempire.battle.repository.StrategyTypeRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;
import com.microgames.fallenempire.battle.repository.EquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassEquipmentRepository;
import com.microgames.fallenempire.battle.entities.OrderBehavior;

/**
 * Datos iniciales del catálogo de batalla. Todos los números son PROVISIONALES:
 * se ajustarán con el simulador de equilibrio. Cada bloque solo se carga si su
 * tabla está vacía, así que cambiar un valor aquí no pisa lo que ya esté en la BD.
 * La matriz de eficacia (fe_damage_multiplier) y las estrategias quedan vacías a propósito.
 *
 * Las órdenes que se añaden después de la primera carga (REINFORCE, ADVANCE) se crean con un bloque "asegurar":
 * solo se insertan si no existen, así aparecen también en una BD ya poblada.
 */
@Configuration
public class SeederBattleCatalog {

    /** Órdenes que aparecen en el menú del jugador (el resto, sin terminar, quedan ocultas). */
    private static final List<String> PLAYER_ORDER_CODES = List.of("HOLD", "ADVANCE", "RECON", "FALL_BACK", "REINFORCE");


    /**
     * Reconocimiento (provisional): en destino sube el tope a 100 y suma cada turno. Con 2 turnos lo de su zona pasa
     * del suelo a 100 y lo de la zona siguiente a ~85.
     */
    private static final double RECON_ZONE_INFO = 45.0;
    private static final double RECON_NEXT_ZONE_INFO = 30.0;
    // Valores de la subida anterior (60 y 40), que también se bajan a los actuales.
    private static final double PREVIOUS_RECON_ZONE_INFO = 60.0;
    private static final double PREVIOUS_RECON_NEXT_ZONE_INFO = 40.0;
    // Valores anteriores, para subirlos una sola vez en las BD ya sembradas (ensureReconAndFighterBoost).
    private static final double OLD_RECON_ZONE_INFO = 40.0;
    private static final double OLD_RECON_NEXT_ZONE_INFO = 25.0;

    /** Sensores de cada clase: tipo y potencia (provisional). */
    private static final Map<String, SensorType> SENSOR_TYPES = Map.of(
            "LIGHT_FIGHTER", SensorType.HIGH_FREQUENCY,
            "HEAVY_FIGHTER", SensorType.HIGH_FREQUENCY,
            "DESTROYER", SensorType.LOW_FREQUENCY,
            "CRUISER", SensorType.LOW_FREQUENCY,
            "BATTLESHIP", SensorType.LOW_FREQUENCY,
            "CAPITAL", SensorType.LOW_FREQUENCY);
    private static final Map<String, Integer> SENSOR_POWER = Map.of(
            "LIGHT_FIGHTER", 200,
            "HEAVY_FIGHTER", 160,
            "DESTROYER", 80,
            "CRUISER", 85,
            "BATTLESHIP", 80,
            "CAPITAL", 90);
    private static final int RECON_DURATION_TURNS = 2;
    /** El reconocimiento va de 1 a RECON_MAX_ZONE_OFFSET zonas adelante (elige el jugador). */
    private static final int RECON_MAX_ZONE_OFFSET = 2;
    /** Sigilo: el enemigo gana un 80 % de la información normal sobre el grupo (además de su firma x0,5). */
    private static final double RECON_DETECTION_FACTOR = 0.8;

    /**
     * Perfil de disparo de cada arma (valores de referencia del sistema de puntería): resolución (firma del blanco
     * contra la que acierta el 75 %), velocidad del proyectil, seguimiento, giro, umbral de fijación y alcance máximo.
     * La distancia ideal sale de los tres del medio: √(velocidad × seguimiento / giro) - 1 zonas. Las ligeras:
     * resolución baja, proyectil rápido y mucho giro (mejores en su zona). Las pesadas: resolución alta, proyectil
     * lento, seguimiento alto y poco giro (mejores a 2-3 zonas). Los misiles no usan la puntería (los para la defensa).
     */
    private static final Map<String, double[]> WEAPON_PROFILES = Map.ofEntries(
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
            Map.entry("ARTILLERY",         new double[] { 40, 2,   8,  1,   1.0, 4 }),
            Map.entry("MAIN_BATTERY",      new double[] { 80, 2,   8,  1,   1.0, 4 }),
            Map.entry("HEAVY_BATTERY",     new double[] { 60, 2,   4.5, 1,  1.0, 4 }));

    /**
     * Maniobrabilidad de cada clase (valor de referencia). Agilidad = velocidad / 100 × maniobrabilidad: caza ligero 4,5,
     * pesado 3,6, destructor 1,6, crucero 0,6, nave de apoyo 0,6, capital 0,4 y acorazado 0,3.
     */
    private static final Map<String, Double> CLASS_MANEUVERABILITY = Map.of(
            "LIGHT_FIGHTER", 3.0,
            "HEAVY_FIGHTER", 3.0,
            "DESTROYER",     2.0,
            "CRUISER",       1.0,
            "BATTLESHIP",    0.75,
            "CAPITAL",       0.8,
            "SUPPORT_SHIP",  1.2);

    /** Prioridad de objetivo de cada arma: el tamaño de blanco que prefiere. */
    private static final Map<String, ShipSize> WEAPON_PREFERRED_SIZES = Map.ofEntries(
            Map.entry("AUTOCANNON", ShipSize.SMALL),
            Map.entry("LIGHT_MISSILE", ShipSize.MEDIUM),
            Map.entry("ASSAULT_CANNON", ShipSize.SMALL),
            Map.entry("HEAVY_MISSILE", ShipSize.LARGE),
            Map.entry("TORPEDO", ShipSize.LARGE),
            Map.entry("ANTI_AIR", ShipSize.SMALL),
            Map.entry("HEAVY_CANNON", ShipSize.MEDIUM),
            Map.entry("MEDIUM_CANNON", ShipSize.MEDIUM),
            Map.entry("SECONDARY_BATTERY", ShipSize.SMALL),
            Map.entry("ARTILLERY", ShipSize.LARGE),
            Map.entry("MAIN_BATTERY", ShipSize.LARGE),
            Map.entry("HEAVY_BATTERY", ShipSize.LARGE));

    /** Clases cuyo arma 1 era la de distancia: se intercambian para que la 1 sea siempre la de corta distancia. */
    private static final Map<String, String> LONG_RANGE_PRIMARY = Map.of(
            "CRUISER", "ARTILLERY",
            "BATTLESHIP", "MAIN_BATTERY",
            "CAPITAL", "HEAVY_BATTERY");

    @Bean
    CommandLineRunner initBattleCatalog(BattleZoneRepository zones,
                                        WeaponRepository weapons,
                                        ShipClassRepository classes,
                                        ShipClassWeaponRepository loadouts,
                                        OrderTypeRepository orders,
                                        OrderTypeModifierRepository orderModifiers,
                                        StrategyTypeRepository strategyTypes,
                                        StrategyTypeModifierRepository strategyModifiers,
                                        EquipmentRepository equipment,
                                        ShipClassEquipmentRepository classEquipment,
                                        BattleSettingsRepository battleSettings) {
        return args -> {
            seedZones(zones);
            if (weapons.count() == 0) {
                seedWeapons(weapons);
            }
            if (classes.count() == 0) {
                seedClasses(classes);
            }
            if (loadouts.count() == 0) {
                seedLoadouts(loadouts, classes, weapons);
            }
            if (orders.count() == 0) {
                seedOrders(orders, orderModifiers, classes);
            }
            normalizeCodes(weapons, orders);
            ensureStructuralOrders(orders);
            ensureAdvanceOrder(orders, orderModifiers);
            ensureShipSizes(classes);
            ensureReconInfo(orders);
            ensureReconCovert(orders);
            ensureWeaponProfiles(weapons);
            ensureLoadoutSlots(classes, weapons, loadouts);
            ensurePlayerOrders(orders);
            ensureMissileDefense(classes);
            ensureInformationModel(classes, weapons, orders);
            ensureReconChoice(orders);
            ensureWeaponNamesAndCooldowns(weapons);
            ensureRevaluation(classes, weapons);
            ensureBombardOrder(orders, orderModifiers, classes);
            ensureWeaponReveal(weapons);
            ensureReconAndFighterBoost(orders, classes);
            ensureFighterEvasionAndSingleMissile(classes, loadouts, weapons);
            ensureShieldNerf(classes);
            ensureTacticalOrders(orders, orderModifiers, classes);
            ensureCombatPatrols(strategyTypes, strategyModifiers);
            ensureBaseStrategy(strategyTypes, strategyModifiers);
            ensureFocusedFire(strategyTypes, strategyModifiers);
            ensureEvasiveManeuvers(strategyTypes, strategyModifiers);
            ensureAimAndFire(strategyTypes, strategyModifiers);
            ensureStrategies(strategyTypes, strategyModifiers);
            ensureFreeStrategies(strategyTypes);
            ensureBombardCooldownMatchesTorpedo(orders, weapons);
            ensureBombardRange(orders);
            ensureSupportShip(classes, weapons, loadouts);
            ensureEnergyTransferOnSupportShip(orders, classes);
            removeObsoleteOrders(orders, orderModifiers);
            ensureSupportFire(orders, orderModifiers, classes);
            ensureCovertMissionTuning(orders, orderModifiers);
            ensureDestroyerOrders(orders, orderModifiers, classes);
            ensureLowerShieldRegenAndFighterMissileDefense(classes);
            ensureArtilleryCooldown(weapons);
            ensureSignatures(classes);
            ensureAimSystem(classes, weapons, orderModifiers);
            ensureSensorEquipment(classes, equipment, classEquipment);
            ensureDestroyerSensorPower(equipment);
            ensureBigShipsLife(classes);
            ensureLightFighterValue(classes);
            ensureSmallShipManeuverability(classes);
            ensureShipValues(classes);
            ensureWeaponDamageRebalance(weapons);
            ensureLoadoutRebalance(classes, weapons, loadouts);
            ensureLifeForNewDamage(classes);
            ensurePropulsion(classes, equipment, classEquipment);
            ensureAfterburners(equipment);
            ensureBombardSensors(orders, orderModifiers);
            ensureMobileArtillery(orders, orderModifiers);
            ensureSupportFireRework(orders, orderModifiers);
            ensureQuickDefenseRework(orders, orderModifiers);
            ensureBattleSettings(battleSettings);
            ensureAmmoCosts(weapons);
            ensureResupplyShips(classes);
            ensureSensorWaves(equipment);
            ensureGenericFireControl(classes, equipment, classEquipment);
            ensureGenericSensors(classes, equipment, classEquipment);
            ensureFireControl(classes, equipment, classEquipment, loadouts, weapons);
            syncShipComponents(classes, equipment, classEquipment, loadouts);
        };
    }

    /**
     * Armamento nuevo por clase: { arma 1 anterior, monturas, arma 2 anterior, monturas, arma 1 nueva, monturas,
     * arma 2 nueva, monturas }. La ranura 1 sigue siendo la de corta distancia.
     */
    private static final Map<String, Object[]> LOADOUT_REBALANCE = Map.of(
            "LIGHT_FIGHTER", new Object[] { "AUTOCANNON", 4, "LIGHT_MISSILE", 1, "AUTOCANNON", 2, "LIGHT_MISSILE", 1 },
            "HEAVY_FIGHTER", new Object[] { "ASSAULT_CANNON", 4, "TORPEDO", 1, "ASSAULT_CANNON", 2, "TORPEDO", 1 },
            "DESTROYER",     new Object[] { "ANTI_AIR", 6, "HEAVY_CANNON", 2, "ANTI_AIR", 4, "HEAVY_CANNON", 2 },
            "CRUISER",       new Object[] { "MEDIUM_CANNON", 6, "ARTILLERY", 4, "MEDIUM_CANNON", 2, "ARTILLERY", 4 },
            "BATTLESHIP",    new Object[] { "SECONDARY_BATTERY", 10, "MAIN_BATTERY", 4, "SECONDARY_BATTERY", 4, "MAIN_BATTERY", 3 },
            "CAPITAL",       new Object[] { "MEDIUM_CANNON", 6, "HEAVY_BATTERY", 3, "SECONDARY_BATTERY", 4, "HEAVY_BATTERY", 2 },
            "SUPPORT_SHIP",  new Object[] { "ANTI_AIR", 2, "SERVICE_BAY", 4, "ANTI_AIR", 2, "SERVICE_BAY", 2 });

    /**
     * Armamento nuevo: caza ligero 2 autocañones y 1 misil ligero, pesado 2 cañones de asalto y 1 torpedo, destructor
     * 4 antiaéreos y 2 cañones pesados, crucero 2 cañones medios y 4 artillerías, acorazado 4 baterías secundarias y
     * 3 principales, capital 4 baterías secundarias y 2 pesadas, nave de apoyo 2 antiaéreos y 2 bahías de servicio.
     * Cada ranura solo cambia si sigue con el arma y las monturas anteriores.
     */
    private void ensureLoadoutRebalance(ShipClassRepository classes, WeaponRepository weapons,
                                        ShipClassWeaponRepository repo) {
        LOADOUT_REBALANCE.forEach((code, v) -> classes.findByCode(code).ifPresent(sc -> {
            for (ShipClassWeapon s : repo.findByShipClassId(sc.getId())) {
                int i = s.getSlot() == 1 ? 0 : s.getSlot() == 2 ? 2 : -1;
                if (i < 0) {
                    continue;
                }
                Weapon oldWeapon = weapons.findByCode((String) v[i]).orElse(null);
                Weapon newWeapon = weapons.findByCode((String) v[i + 4]).orElse(null);
                // por id: fuera de una transacción el arma de la ranura es un proxy lazy
                if (oldWeapon == null || newWeapon == null || !s.getWeapon().getId().equals(oldWeapon.getId())
                        || s.getMounts() != (int) v[i + 1]) {
                    continue;
                }
                s.setWeapon(newWeapon);
                s.setMounts((int) v[i + 5]);
                repo.save(s);
            }
        }));
    }

    /**
     * Vida con el daño nuevo: { casco, escudo, regeneración } anteriores y nuevos. Con menos monturas y el daño nuevo
     * el crucero hace la mitad de daño por turno, así que la vida baja en proporción (casco, escudo y regeneración por
     * igual) para que las naves tarden lo mismo en caer, y cada clase queda en su vida efectiva objetivo de la tabla de
     * valor (el caza ligero, algo por encima). La nave de apoyo no cambia. Solo si siguen los valores anteriores.
     */
    private static final Map<String, int[]> LIFE_FOR_NEW_DAMAGE = Map.of(
            "LIGHT_FIGHTER", new int[] { 120, 40, 8, 60, 20, 4 },
            "HEAVY_FIGHTER", new int[] { 240, 80, 12, 110, 35, 5 },
            "DESTROYER",     new int[] { 960, 400, 60, 430, 180, 25 },
            "CRUISER",       new int[] { 1560, 700, 75, 800, 360, 40 },
            "BATTLESHIP",    new int[] { 6800, 2600, 90, 3500, 1350, 45 },
            "CAPITAL",       new int[] { 5000, 6000, 340, 2600, 3100, 175 });

    private void ensureLifeForNewDamage(ShipClassRepository classes) {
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
    private static final Map<String, int[]> SIGNATURE_REBALANCE = Map.of(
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
    private void ensureSignatures(ShipClassRepository classes) {
        SIGNATURE_REBALANCE.forEach((code, v) -> classes.findByCode(code).ifPresent(c -> {
            if (c.getSignature() == v[0]) {
                c.setSignature(v[1]);
                classes.save(c);
            }
        }));
    }

    /** Vida de las naves grandes: { casco anterior, casco nuevo, escudo anterior, escudo nuevo } por nave. */
    private static final Map<String, int[]> BIG_SHIPS_LIFE = Map.of(
            "BATTLESHIP", new int[] { 4080, 6800, 1300, 2600 },
            "CAPITAL",    new int[] { 2520, 5000, 2500, 6000 });

    /**
     * Más vida para el acorazado y la capital, que se quedaban cortos para su valor (firma^0,8 repartida por su rol,
     * en la herramienta de administración): acorazado casco 6800 y escudo 2600, capital casco 5000 y escudo 6000.
     * Solo cambia los valores que siguen siendo los anteriores.
     */
    private void ensureBigShipsLife(ShipClassRepository classes) {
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
    private void ensureLightFighterValue(ShipClassRepository classes) {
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
    private static final Map<String, double[]> SMALL_SHIP_MANEUVERABILITY = Map.of(
            "LIGHT_FIGHTER", new double[] { 3.0, 5.0 },
            "HEAVY_FIGHTER", new double[] { 3.0, 4.0 },
            "DESTROYER",     new double[] { 2.0, 3.0 });

    /** Sube la maniobrabilidad de cazas y destructores; solo si siguen con el valor anterior (no pisa la herramienta). */
    private void ensureSmallShipManeuverability(ShipClassRepository classes) {
        SMALL_SHIP_MANEUVERABILITY.forEach((code, v) -> classes.findByCode(code).ifPresent(c -> {
            if (Math.abs(c.getManeuverability() - v[0]) < 1e-9) {
                c.setManeuverability(v[1]);
                classes.save(c);
            }
        }));
    }

    /** Daño y penetración anteriores de cada arma (los nuevos están en WEAPON_DAMAGE): { daño, penetración }. */
    private static final Map<String, int[]> PREVIOUS_WEAPON_DAMAGE = Map.ofEntries(
            Map.entry("AUTOCANNON",        new int[] { 21, 4 }),
            Map.entry("ANTI_AIR",          new int[] { 21, 5 }),
            Map.entry("ASSAULT_CANNON",    new int[] { 34, 10 }),
            Map.entry("LIGHT_MISSILE",     new int[] { 89, 30 }),
            Map.entry("MEDIUM_CANNON",     new int[] { 55, 25 }),
            Map.entry("SECONDARY_BATTERY", new int[] { 55, 25 }),
            Map.entry("HEAVY_CANNON",      new int[] { 144, 40 }),
            Map.entry("ARTILLERY",         new int[] { 233, 70 }),
            Map.entry("HEAVY_BATTERY",     new int[] { 233, 70 }),
            Map.entry("TORPEDO",           new int[] { 377, 90 }),
            Map.entry("MAIN_BATTERY",      new int[] { 610, 120 }));

    /**
     * Daño y penetración nuevos de las armas (WEAPON_DAMAGE), solo en las que siguen con los anteriores; y el misil
     * pesado, un arma nueva que aún no lleva ninguna clase (recarga 2, alcance 2, interceptable).
     */
    private void ensureWeaponDamageRebalance(WeaponRepository repo) {
        PREVIOUS_WEAPON_DAMAGE.forEach((code, old) -> repo.findByCode(code).ifPresent(w -> {
            int[] v = WEAPON_DAMAGE.get(code);
            if (v != null && Math.round(w.getDamage()) == old[0] && Math.round(w.getPenetration()) == old[1]) {
                w.setDamage(v[0]);
                w.setPenetration(v[1]);
                repo.save(w);
            }
        }));
        if (repo.findByCode("HEAVY_MISSILE").isEmpty()) {
            int[] v = WEAPON_DAMAGE.get("HEAVY_MISSILE");
            weapon(repo, "HEAVY_MISSILE", "Misil pesado", v[0], v[1], 2, 2, true, 1, 0);
            repo.findByCode("HEAVY_MISSILE").ifPresent(w -> {
                double[] reveal = WEAPON_REVEAL.get("HEAVY_MISSILE");
                w.setRevealGain(reveal[0]);
                w.setRevealCap(reveal[1]);
                repo.save(w);
            });
        }
    }

    /** Exponente del valor sembrado: valor = firma^VALUE_EXPONENT (algo menos que proporcional al tamaño). */
    private static final double VALUE_EXPONENT = 0.8;

    /** Rol de cada clase y reparto de su valor: { ataque, resistencia, utilidad } en %. */
    private record ShipRole(String label, int offense, int defense, int utility) {
    }

    private static final Map<String, ShipRole> SHIP_ROLES = Map.of(
            "LIGHT_FIGHTER", new ShipRole("Explorador: sensores, agilidad y reconocimiento", 45, 20, 35),
            "HEAVY_FIGHTER", new ShipRole("Ataque rápido", 60, 25, 15),
            "DESTROYER",     new ShipRole("Escolta antimisil", 40, 35, 25),
            "CRUISER",       new ShipRole("Línea: artillería", 55, 35, 10),
            "SUPPORT_SHIP",  new ShipRole("Reparación", 5, 45, 50),
            "BATTLESHIP",    new ShipRole("Aguante", 40, 55, 5),
            "CAPITAL",       new ShipRole("Mando", 25, 50, 25));

    /**
     * Valor y rol de cada clase, guardados en la BD: valor = firma^0,8 (redondeado a 1 decimal) y el reparto de su rol.
     * Solo en las clases sin valor todavía, así no pisa ajustes hechos a mano. Va después de los cambios de firma.
     */
    private void ensureShipValues(ShipClassRepository classes) {
        for (ShipClass c : classes.findAll()) {
            ShipRole r = SHIP_ROLES.get(c.getCode());
            if (c.getValue() > 0 || r == null) {
                continue;
            }
            c.setValue(Math.round(Math.pow(Math.max(1, c.getSignature()), VALUE_EXPONENT) * 10) / 10.0);
            c.setRole(r.label());
            c.setOffenseShare(r.offense());
            c.setDefenseShare(r.defense());
            c.setUtilityShare(r.utility());
            classes.save(c);
        }
    }

    /** Nombre del sensor de cada clase, como pieza de equipamiento. */
    /** Propulsores estándar: { código, nombre, empuje }. Velocidad = 100 × √(empuje total / firma). */
    private static final String[][] THRUSTERS = {
            { "THRUSTER_LIGHT", "Propulsor ligero estándar", "9" },
            { "THRUSTER_MEDIUM", "Propulsor medio estándar", "7.5" },
            { "THRUSTER_HEAVY", "Propulsor pesado estándar", "17" } };

    /**
     * Postquemadores de los propulsores estándar: empuje ×2,25 (velocidad ×1,5, como la antigua vuelta rápida) y
     * firma ×1,5. Se encienden al volver de una misión cumplida.
     */
    private static final double AFTERBURNER_THRUST = 2.25;
    private static final double AFTERBURNER_SIGNATURE = 1.5;

    /** Pone los postquemadores a los propulsores estándar que aún no los tienen (valores por defecto 1 y 1). */
    private void ensureAfterburners(EquipmentRepository equipment) {
        for (String[] t : THRUSTERS) {
            equipment.findByCode(t[0])
                    .filter(e -> e.getAfterburnerThrust() == 1.0 && e.getAfterburnerSignature() == 1.0)
                    .ifPresent(e -> {
                        e.setAfterburnerThrust(AFTERBURNER_THRUST);
                        e.setAfterburnerSignature(AFTERBURNER_SIGNATURE);
                        equipment.save(e);
                    });
        }
    }

    /** Ajustes generales de las batallas: una sola fila, con los suministros iniciales por defecto (1000). */
    private void ensureBattleSettings(BattleSettingsRepository repo) {
        if (repo.count() == 0) {
            repo.save(new BattleSettings());
        }
    }

    /** Coste de reponer 1 munición, por arma: ligeras 1, medianas 2, pesadas 4, misiles y torpedos 5, bahía 2. */
    private static final Map<String, Double> AMMO_COSTS = Map.ofEntries(
            Map.entry("AUTOCANNON", 1.0), Map.entry("ASSAULT_CANNON", 1.0), Map.entry("ANTI_AIR", 1.0),
            Map.entry("MEDIUM_CANNON", 2.0), Map.entry("SECONDARY_BATTERY", 2.0), Map.entry("HEAVY_CANNON", 2.0),
            Map.entry("ARTILLERY", 4.0), Map.entry("MAIN_BATTERY", 4.0), Map.entry("HEAVY_BATTERY", 4.0),
            Map.entry("LIGHT_MISSILE", 5.0), Map.entry("HEAVY_MISSILE", 5.0), Map.entry("TORPEDO", 5.0),
            Map.entry("SERVICE_BAY", 2.0));

    /** Pone el coste de la munición a las armas que siguen con el valor por defecto (1). */
    private void ensureAmmoCosts(WeaponRepository repo) {
        AMMO_COSTS.forEach((code, cost) -> repo.findByCode(code)
                .filter(w -> w.getAmmoCost() == 1.0 && cost != 1.0)
                .ifPresent(w -> {
                    w.setAmmoCost(cost);
                    repo.save(w);
                }));
    }

    /** Munición por nave que reparten cada turno la capital y la nave de apoyo. */
    private static final int RESUPPLY_AMMO = 10;

    private void ensureResupplyShips(ShipClassRepository repo) {
        for (String code : List.of("CAPITAL", "SUPPORT_SHIP")) {
            repo.findByCode(code).filter(c -> c.getResupplyAmmo() == 0).ifPresent(c -> {
                c.setResupplyAmmo(RESUPPLY_AMMO);
                repo.save(c);
            });
        }
    }

    /** Artillería móvil (antes Artillería): el enemigo pierde un 20 % más rápido la información mientras espera. */
    private static final String MOBILE_ARTILLERY_NAME = "Artillería móvil";
    private static final double MOBILE_ARTILLERY_INFO_LOSS = 1.2;

    private void ensureMobileArtillery(OrderTypeRepository repo, OrderTypeModifierRepository modRepo) {
        repo.findByCode("BARRAGE").filter(o -> !MOBILE_ARTILLERY_NAME.equals(o.getName())).ifPresent(o -> {
            o.setName(MOBILE_ARTILLERY_NAME);
            repo.save(o);
            boolean present = modRepo.findByOrderTypeId(o.getId()).stream()
                    .anyMatch(m -> m.getStat() == ModifierStat.INFO_LOSS);
            if (!present) {
                modifier(modRepo, o, null, ModifierStat.INFO_LOSS, ModifierOperation.MULTIPLY,
                        MOBILE_ARTILLERY_INFO_LOSS);
            }
        });
    }

    /** Sensores del bombardeo en destino: potencia ×2 frente a los enemigos de su zona, solo el turno en destino. */
    private static final double BOMBARD_STATION_SENSORS = 2.0;

    private void ensureBombardSensors(OrderTypeRepository repo, OrderTypeModifierRepository modRepo) {
        repo.findByCode("BOMBARD").ifPresent(bombard -> {
            boolean present = modRepo.findByOrderTypeId(bombard.getId()).stream()
                    .anyMatch(m -> m.getStat() == ModifierStat.SENSORS_SAME_ZONE);
            if (!present) {
                OrderTypeModifier m = modifier(modRepo, bombard, null, ModifierStat.SENSORS_SAME_ZONE,
                        ModifierOperation.MULTIPLY, BOMBARD_STATION_SENSORS);
                m.setOnStation(true);
                modRepo.save(m);
            }
        });
    }

    /** Propulsión de cada clase: propulsor y número de propulsores. */
    private static final Map<String, Object[]> CLASS_PROPULSION = Map.of(
            "LIGHT_FIGHTER", new Object[] { "THRUSTER_LIGHT", 2 },
            "HEAVY_FIGHTER", new Object[] { "THRUSTER_LIGHT", 2 },
            "DESTROYER",     new Object[] { "THRUSTER_MEDIUM", 2 },
            "CRUISER",       new Object[] { "THRUSTER_MEDIUM", 2 },
            "SUPPORT_SHIP",  new Object[] { "THRUSTER_MEDIUM", 3 },
            "BATTLESHIP",    new Object[] { "THRUSTER_HEAVY", 1 },
            "CAPITAL",       new Object[] { "THRUSTER_HEAVY", 2 });

    /**
     * La velocidad sale de la propulsión: crea los propulsores estándar si faltan y monta en cada clase sin
     * propulsión la suya (CLASS_PROPULSION). Lo ya montado (también lo cambiado en la herramienta) no se toca.
     */
    private void ensurePropulsion(ShipClassRepository classes, EquipmentRepository equipment,
                                  ShipClassEquipmentRepository classEquipment) {
        for (String[] t : THRUSTERS) {
            if (equipment.findByCode(t[0]).isEmpty()) {
                Equipment e = new Equipment();
                e.setCode(t[0]);
                e.setName(t[1]);
                e.setType(EquipmentType.PROPULSION);
                e.setThrust(Double.parseDouble(t[2]));
                e.setDescription("Empuje " + t[2].replace('.', ',') + " por propulsor.");
                equipment.save(e);
            }
        }
        Map<Long, EquipmentType> typeById = new java.util.HashMap<>();
        equipment.findAll().forEach(e -> typeById.put(e.getId(), e.getType()));
        for (ShipClass c : classes.findAll()) {
            Object[] p = CLASS_PROPULSION.get(c.getCode());
            if (p == null) {
                continue;
            }
            // por id: la pieza montada es perezosa y aquí no hay sesión abierta
            boolean mounted = classEquipment.findByShipClassId(c.getId()).stream()
                    .anyMatch(m -> typeById.get(m.getEquipment().getId()) == EquipmentType.PROPULSION);
            if (mounted) {
                continue;
            }
            ShipClassEquipment m = new ShipClassEquipment();
            m.setShipClass(c);
            m.setEquipment(equipment.findByCode((String) p[0]).orElseThrow());
            m.setQuantity((Integer) p[1]);
            classEquipment.save(m);
        }
    }

    /** Tipo de onda del sensor de cada clase: los cazas, onda corta; el destructor, media; la capital, profunda. */
    private static final Map<String, WaveType> SENSOR_WAVES = Map.of(
            "LIGHT_FIGHTER", WaveType.SHORT,
            "HEAVY_FIGHTER", WaveType.SHORT,
            "DESTROYER",     WaveType.MEDIUM,
            "CRUISER",       WaveType.LONG,
            "BATTLESHIP",    WaveType.LONG,
            "SUPPORT_SHIP",  WaveType.LONG,
            "CAPITAL",       WaveType.DEEP);

    /** Los sensores sin tipo de onda reciben el de su clase (SENSOR_<clase>); los demás, onda larga. */
    private void ensureSensorWaves(EquipmentRepository equipment) {
        for (Equipment e : equipment.findAll()) {
            if (e.getType() != EquipmentType.SENSOR || e.getWaveType() != null) {
                continue;
            }
            String classCode = e.getCode().startsWith("SENSOR_") ? e.getCode().substring("SENSOR_".length()) : "";
            e.setWaveType(SENSOR_WAVES.getOrDefault(classCode, WaveType.LONG));
            equipment.save(e);
        }
    }

    /** Vuelve a calcular en cada clase la velocidad y los sensores a partir de su equipamiento (ShipComponents). */
    private void syncShipComponents(ShipClassRepository classes, EquipmentRepository equipment,
                                    ShipClassEquipmentRepository classEquipment, ShipClassWeaponRepository loadouts) {
        Map<Long, Equipment> byId = new java.util.HashMap<>();
        equipment.findAll().forEach(e -> byId.put(e.getId(), e));
        for (ShipClass c : classes.findAll()) {
            List<ShipComponents.Mount> mounts = classEquipment.findByShipClassId(c.getId()).stream()
                    .map(m -> new ShipComponents.Mount(byId.get(m.getEquipment().getId()), m.getQuantity(), m.getSlot()))
                    .toList();
            if (mounts.isEmpty()) {
                continue;
            }
            loadouts.saveAll(ShipComponents.applyFireControl(loadouts.findByShipClassId(c.getId()), mounts));
            int speed = c.getSpeed();
            int sensors = c.getSensors();
            var sensorType = c.getSensorType();
            var waveType = c.getWaveType();
            ShipComponents.apply(c, mounts);
            if (speed != c.getSpeed() || sensors != c.getSensors() || sensorType != c.getSensorType()
                    || waveType != c.getWaveType()) {
                classes.save(c);
            }
        }
    }

    /** Los 4 sensores genéricos: código, nombre, potencia, frecuencia, onda y descripción. */
    private static final List<Object[]> GENERIC_SENSORS = List.of(
            new Object[] { "SENSOR_RECON", "Sensores de reconocimiento", 200, SensorType.MEDIUM_FREQUENCY, WaveType.SHORT,
                    "Para explorar: mucha potencia y alcance medio; ven hasta los cazas más pequeños." },
            new Object[] { "SENSOR_SURVEILLANCE", "Sensores de vigilancia", 120, SensorType.HIGH_FREQUENCY, WaveType.SHORT,
                    "Vigilan su entorno: ven con detalle hasta los cazas cercanos, pero no ven lejos." },
            new Object[] { "SENSOR_COMBAT", "Sensores de combate", 80, SensorType.LOW_FREQUENCY, WaveType.LONG,
                    "De línea: sitúan naves medianas y grandes a mucha distancia; a los cazas apenas los distinguen." },
            new Object[] { "SENSOR_BOMBARD", "Sensores de bombardeo", 120, SensorType.HIGH_FREQUENCY, WaveType.LONG,
                    "Para atacar naves grandes de cerca: las ven muy bien a corta distancia; a los cazas, mal." });

    /** Sensor genérico de cada clase; las clases nuevas llevan los de combate. */
    private static String genericSensor(String classCode) {
        return switch (classCode) {
            case "LIGHT_FIGHTER" -> "SENSOR_RECON";
            case "HEAVY_FIGHTER" -> "SENSOR_BOMBARD";
            case "DESTROYER", "SUPPORT_SHIP" -> "SENSOR_SURVEILLANCE";
            default -> "SENSOR_COMBAT";
        };
    }

    /**
     * Cuatro sensores genéricos en vez de uno por clase: los crea si faltan, monta el de su clase en lugar de los
     * antiguos (SENSOR_<clase>) y borra estos. No toca las clases que ya llevan uno de los genéricos.
     */
    private void ensureGenericSensors(ShipClassRepository classes, EquipmentRepository equipment,
                                      ShipClassEquipmentRepository classEquipment) {
        java.util.Set<String> generic = new java.util.HashSet<>();
        for (Object[] g : GENERIC_SENSORS) {
            String code = (String) g[0];
            generic.add(code);
            if (equipment.findByCode(code).isEmpty()) {
                Equipment n = new Equipment();
                n.setCode(code);
                n.setName((String) g[1]);
                n.setType(EquipmentType.SENSOR);
                n.setPower((Integer) g[2]);
                n.setSensorType((SensorType) g[3]);
                n.setWaveType((WaveType) g[4]);
                n.setDescription((String) g[5]);
                equipment.save(n);
            }
        }
        List<Equipment> old = equipment.findAll().stream()
                .filter(e -> e.getType() == EquipmentType.SENSOR && !generic.contains(e.getCode())
                        && e.getCode().startsWith("SENSOR_"))
                .toList();
        if (old.isEmpty()) {
            return;
        }
        java.util.Set<Long> oldIds = new java.util.HashSet<>();
        old.forEach(e -> oldIds.add(e.getId()));
        // por id: las relaciones del montaje son perezosas y aquí no hay sesión abierta
        Map<Long, String> classCodes = new java.util.HashMap<>();
        classes.findAll().forEach(c -> classCodes.put(c.getId(), c.getCode()));
        for (ShipClassEquipment m : classEquipment.findAll()) {
            if (oldIds.contains(m.getEquipment().getId())) {
                equipment.findByCode(genericSensor(classCodes.getOrDefault(m.getShipClass().getId(), ""))).ifPresent(g -> {
                    m.setEquipment(g);
                    classEquipment.save(m);
                });
            }
        }
        equipment.deleteAll(old);
    }

    private static final int DEFAULT_CHANNELS = 3;

    /** Las 5 computadoras de tiro genéricas: código, nombre y adquisición (todas con 3 canales). */
    private static final List<Object[]> GENERIC_FIRE_CONTROLS = List.of(
            new Object[] { "FIRE_CONTROL_FIGHTER",   "Computadora de tiro de caza",    0.6 },
            new Object[] { "FIRE_CONTROL_ESCORT",    "Computadora de tiro de escolta", 0.5 },
            new Object[] { "FIRE_CONTROL_LINE",      "Computadora de tiro de línea",   0.4 },
            new Object[] { "FIRE_CONTROL_AUXILIARY", "Computadora de tiro auxiliar",   0.3 },
            new Object[] { "FIRE_CONTROL_HEAVY",     "Computadora de tiro pesada",     0.25 });

    /** Genérica de cada clase (la de su antigua adquisición); las clases nuevas llevan la de línea. */
    private static String genericFireControl(String classCode) {
        return switch (classCode) {
            case "LIGHT_FIGHTER" -> "FIRE_CONTROL_FIGHTER";
            case "HEAVY_FIGHTER", "DESTROYER" -> "FIRE_CONTROL_ESCORT";
            case "SUPPORT_SHIP" -> "FIRE_CONTROL_AUXILIARY";
            case "BATTLESHIP" -> "FIRE_CONTROL_HEAVY";
            default -> "FIRE_CONTROL_LINE";
        };
    }

    /**
     * Cinco computadoras de tiro genéricas en vez de una por clase y ranura: las crea si faltan, pasa a la genérica de
     * su clase las ranuras que llevaban una de las antiguas (FIRE_CONTROL_<clase>_<ranura>) y borra estas.
     */
    private void ensureGenericFireControl(ShipClassRepository classes, EquipmentRepository equipment,
                                          ShipClassEquipmentRepository classEquipment) {
        java.util.Set<String> generic = new java.util.HashSet<>();
        for (Object[] g : GENERIC_FIRE_CONTROLS) {
            String code = (String) g[0];
            generic.add(code);
            if (equipment.findByCode(code).isEmpty()) {
                Equipment n = new Equipment();
                n.setCode(code);
                n.setName((String) g[1]);
                n.setType(EquipmentType.FIRE_CONTROL);
                n.setChannels(DEFAULT_CHANNELS);
                n.setAcquisition((Double) g[2]);
                n.setDescription("Sigue hasta " + DEFAULT_CHANNELS + " blancos a la vez (Prioritario, Oportunidad y "
                        + "Sostenido) y gana fijación sobre ellos cada turno.");
                equipment.save(n);
            }
        }
        List<Equipment> old = equipment.findAll().stream()
                .filter(e -> e.getType() == EquipmentType.FIRE_CONTROL && !generic.contains(e.getCode())
                        && e.getCode().startsWith("FIRE_CONTROL_"))
                .toList();
        if (old.isEmpty()) {
            return;
        }
        java.util.Set<Long> oldIds = new java.util.HashSet<>();
        old.forEach(e -> oldIds.add(e.getId()));
        // por id: las relaciones del montaje son perezosas y aquí no hay sesión abierta
        Map<Long, String> classCodes = new java.util.HashMap<>();
        classes.findAll().forEach(c -> classCodes.put(c.getId(), c.getCode()));
        for (ShipClassEquipment m : classEquipment.findAll()) {
            if (oldIds.contains(m.getEquipment().getId())) {
                equipment.findByCode(genericFireControl(classCodes.getOrDefault(m.getShipClass().getId(), ""))).ifPresent(g -> {
                    m.setEquipment(g);
                    classEquipment.save(m);
                });
            }
        }
        equipment.deleteAll(old);
    }

    /**
     * Monta en cada ranura de armas sin computadora de tiro la genérica de su clase (genericFireControl). Solo para las ranuras que aún no tienen computadora; las
     * bahías de servicio no la necesitan.
     */
    private void ensureFireControl(ShipClassRepository classes, EquipmentRepository equipment,
                                   ShipClassEquipmentRepository classEquipment, ShipClassWeaponRepository loadouts,
                                   WeaponRepository weapons) {
        java.util.Set<Long> serviceWeapons = new java.util.HashSet<>();
        weapons.findAll().stream().filter(Weapon::isService).forEach(w -> serviceWeapons.add(w.getId()));
        Map<Long, EquipmentType> typeById = new java.util.HashMap<>();
        equipment.findAll().forEach(e -> typeById.put(e.getId(), e.getType()));
        for (ShipClass c : classes.findAll()) {
            List<ShipClassEquipment> mounted = classEquipment.findByShipClassId(c.getId());
            for (ShipClassWeapon slot : loadouts.findByShipClassId(c.getId())) {
                if (serviceWeapons.contains(slot.getWeapon().getId())) {
                    continue;
                }
                // por id: la pieza montada es perezosa y aquí no hay sesión abierta
                boolean has = mounted.stream().anyMatch(m -> m.getSlot() != null && m.getSlot() == slot.getSlot()
                        && typeById.get(m.getEquipment().getId()) == EquipmentType.FIRE_CONTROL);
                if (has) {
                    continue;
                }
                Equipment e = equipment.findByCode(genericFireControl(c.getCode())).orElse(null);
                if (e == null) {
                    continue;
                }
                ShipClassEquipment m = new ShipClassEquipment();
                m.setShipClass(c);
                m.setEquipment(e);
                m.setSlot(slot.getSlot());
                classEquipment.save(m);
            }
        }
    }

    private static final Map<String, String> SENSOR_EQUIPMENT_NAMES = Map.of(
            "LIGHT_FIGHTER", "Radar de barrido ligero",
            "HEAVY_FIGHTER", "Radar de barrido pesado",
            "DESTROYER",     "Matriz de destructor",
            "CRUISER",       "Matriz de crucero",
            "BATTLESHIP",    "Matriz de acorazado",
            "CAPITAL",       "Red de mando de la capital",
            "SUPPORT_SHIP",  "Matriz de apoyo");

    /**
     * Los sensores como equipamiento: una pieza por clase (SENSOR_<clase>) con el tipo y la potencia que tiene la clase,
     * montada en ella. Solo se crea para las clases que aún no tienen sensor montado. Por ahora es un catálogo: el
     * combate sigue leyendo ShipClass.sensors y sensorType.
     */
    /** Potencia de los sensores del destructor: de 80 a 65 (con 8 naves y onda media veía demasiado de lejos). */
    private void ensureDestroyerSensorPower(EquipmentRepository equipment) {
        equipment.findByCode("SENSOR_DESTROYER").filter(e -> e.getPower() == 80).ifPresent(e -> {
            e.setPower(DESTROYER_SENSOR_POWER);
            equipment.save(e);
        });
    }

    private static final int DESTROYER_SENSOR_POWER = 65;

    private void ensureSensorEquipment(ShipClassRepository classes, EquipmentRepository equipment,
                                       ShipClassEquipmentRepository classEquipment) {
        Map<Long, EquipmentType> typeById = new java.util.HashMap<>();
        equipment.findAll().forEach(e -> typeById.put(e.getId(), e.getType()));
        for (ShipClass c : classes.findAll()) {
            if (c.getSensorType() == null) {
                continue;
            }
            // por id: la pieza montada es perezosa y aquí no hay sesión abierta
            boolean mounted = classEquipment.findByShipClassId(c.getId()).stream()
                    .anyMatch(m -> typeById.get(m.getEquipment().getId()) == EquipmentType.SENSOR);
            if (mounted) {
                continue;
            }
            String code = "SENSOR_" + c.getCode();
            Equipment e = equipment.findByCode(code).orElseGet(() -> {
                Equipment n = new Equipment();
                n.setCode(code);
                n.setName(SENSOR_EQUIPMENT_NAMES.getOrDefault(c.getCode(), "Sensores de " + c.getName()));
                n.setType(EquipmentType.SENSOR);
                n.setSensorType(c.getSensorType());
                n.setPower(c.getSensors());
                n.setWaveType(SENSOR_WAVES.getOrDefault(c.getCode(), WaveType.LONG));
                n.setDescription(c.getSensorType().getDescription());
                return equipment.save(n);
            });
            ShipClassEquipment m = new ShipClassEquipment();
            m.setShipClass(c);
            m.setEquipment(e);
            classEquipment.save(m);
        }
    }

    /** La artillería del crucero recarga 2 turnos (antes 3): dispara cada 3. Solo si sigue con el valor anterior. */
    private void ensureArtilleryCooldown(WeaponRepository repo) {
        repo.findByCode("ARTILLERY").filter(w -> w.getCooldownTurns() == 3).ifPresent(w -> {
            w.setCooldownTurns(2);
            repo.save(w);
        });
    }

    /** Regeneración de escudo por nave: { anterior, nueva } (un 25 % menos, redondeado). */
    private static final Map<String, int[]> SHIELD_REGEN_CUT = Map.of(
            "LIGHT_FIGHTER", new int[] { 10, 8 },
            "HEAVY_FIGHTER", new int[] { 16, 12 },
            "DESTROYER",     new int[] { 80, 60 },
            "CRUISER",       new int[] { 100, 75 },
            "BATTLESHIP",    new int[] { 120, 90 },
            "CAPITAL",       new int[] { 450, 340 },
            "SUPPORT_SHIP",  new int[] { 140, 105 });
    /** Defensa antimisil del caza ligero: { anterior, nueva }. */
    private static final double[] LIGHT_FIGHTER_MISSILE_DEFENSE = { 0.60, 0.70 };

    /**
     * Menos regeneración de escudo en todas las clases (SHIELD_REGEN_CUT) y más defensa antimisil para el caza ligero
     * (60 % -> 70 %). Solo cambia los valores que siguen siendo los anteriores.
     */
    private void ensureLowerShieldRegenAndFighterMissileDefense(ShipClassRepository repo) {
        SHIELD_REGEN_CUT.forEach((code, v) -> repo.findByCode(code).ifPresent(c -> {
            if (c.getShieldRegen() == v[0]) {
                c.setShieldRegen(v[1]);
                repo.save(c);
            }
        }));
        repo.findByCode("LIGHT_FIGHTER").ifPresent(c -> {
            if (Math.abs(c.getMissileDefense() - LIGHT_FIGHTER_MISSILE_DEFENSE[0]) < 1e-9) {
                c.setMissileDefense(LIGHT_FIGHTER_MISSILE_DEFENSE[1]);
                repo.save(c);
            }
        });
    }

    /** Órdenes que ya no se usan: las tres de las primeras pruebas y la Incursión, que nunca llegó al menú. */
    private static final List<String> OBSOLETE_ORDERS = List.of("STRIKE", "ARTILLERY_MISSION", "ASSAULT", "COVER");

    /**
     * Borra las órdenes obsoletas con sus modificadores y sus clases permitidas. Si alguna batalla aún la usa (una
     * orden, un enfriamiento o una misión), la deja: no se pierden datos de partidas en curso.
     */
    private void removeObsoleteOrders(OrderTypeRepository orders, OrderTypeModifierRepository modifiers) {
        for (String code : OBSOLETE_ORDERS) {
            orders.findWithClassesByCode(code).ifPresent(o -> {
                try {
                    modifiers.deleteAll(modifiers.findByOrderTypeId(o.getId()));
                    o.getAllowedClasses().clear();
                    orders.delete(orders.save(o));
                } catch (DataIntegrityViolationException e) {
                    // aún la usa alguna batalla: se intentará en el próximo arranque
                }
            });
        }
    }

    /**
     * Fuego de apoyo (caza pesado): viaja a la zona objetivo (la suya o la siguiente hacia el enemigo), combatiendo
     * por el camino, y al llegar, solo ese turno, sus armas siguen mejor al blanco (seguimiento ×2), a cambio de
     * evasión y delación. Después vuelve a su zona de origen. El enfriamiento empieza al volver.
     */
    private static final double SUPPORT_FIRE_TRACKING = 2.0;
    private static final double SUPPORT_FIRE_EVASION = 0.8;
    private static final double SUPPORT_FIRE_REVEAL = 1.5;

    private void ensureSupportFire(OrderTypeRepository repo, OrderTypeModifierRepository modRepo,
                                   ShipClassRepository classes) {
        tacticalOrder(repo, modRepo, classes, "SUPPORT_FIRE", "Fuego de apoyo", OrderBehavior.STANDARD,
                "HEAVY_FIGHTER", 1, 2, 0, false, new Object[][] {
                        { ModifierStat.TRACKING, SUPPORT_FIRE_TRACKING },
                        { ModifierStat.EVASION, SUPPORT_FIRE_EVASION },
                        { ModifierStat.CANNON_REVEAL, SUPPORT_FIRE_REVEAL } });
        // Misión de ataque: zona objetivo a elegir entre la suya (0) y la siguiente (1), bonificaciones solo en destino y
        // vuelta al origen.
        repo.findByCode("SUPPORT_FIRE").filter(o -> !o.isAutoReturn()).ifPresent(o -> {
            o.setBehavior(OrderBehavior.STANDARD);
            o.setMovementMode(MovementMode.ADVANCE);
            o.setZoneOffset(0);
            o.setMaxZoneOffset(1);
            o.setDurationTurns(1);
            o.setAutoReturn(true);
            o.setModifiersOnStation(true);
            repo.save(o);
        });
    }

    /** Fuego de apoyo nuevo: marcha al 100 % y cadencia ×0,5 (el doble de rápida) en la ida y en destino. */
    private static final int SUPPORT_FIRE_THROTTLE = 100;
    private static final double SUPPORT_FIRE_CADENCE = 0.5;
    /** Superioridad aérea: marcha 100 % en la ida y en destino; allí, potencia de los sensores y adquisición ×1,5. */
    /** Atraer el fuego: marcha 100 % (más agilidad y más firma) y cadencia de sus armas ×0,5. */
    private static final int DRAW_FIRE_THROTTLE = 100;
    private static final double DRAW_FIRE_CADENCE = 0.5;
    private static final int AIR_SUPERIORITY_THROTTLE = 100;
    private static final double AIR_SUPERIORITY_SENSORS = 1.5;
    private static final double AIR_SUPERIORITY_ACQUISITION = 1.5;

    /**
     * El fuego de apoyo tenía, solo en destino, seguimiento ×2, evasión ×0,8 y delación de los cañones ×1,5. Ahora va
     * al 100 % de marcha, con la cadencia de sus armas ×0,5 durante la misión, se queda 1 turno en la zona elegida y
     * vuelve con los postquemadores. Se convierte la fila antigua, reconocible por su modificador TRACKING.
     */
    private void ensureSupportFireRework(OrderTypeRepository repo, OrderTypeModifierRepository modRepo) {
        repo.findByCode("SUPPORT_FIRE").ifPresent(o -> {
            List<OrderTypeModifier> mods = modRepo.findByOrderTypeId(o.getId());
            if (mods.stream().noneMatch(m -> m.getStat() == ModifierStat.TRACKING)) {
                return;
            }
            modRepo.deleteAll(mods);
            modifier(modRepo, o, null, ModifierStat.CADENCE, ModifierOperation.MULTIPLY, SUPPORT_FIRE_CADENCE);
            o.setModifiersOnStation(false);
            o.setThrottle(SUPPORT_FIRE_THROTTLE);
            repo.save(o);
        });
    }

    /** Defensa rápida: sensores ×1,25 y adquisición ×1,5 (antes, sensores ×0,75 y adquisición ×1,25). */
    private void ensureQuickDefenseRework(OrderTypeRepository repo, OrderTypeModifierRepository modRepo) {
        repo.findByCode("QUICK_DEFENSE").ifPresent(o -> {
            for (OrderTypeModifier m : modRepo.findByOrderTypeId(o.getId())) {
                if (m.getStat() == ModifierStat.SENSORS && m.getAmount() < 1) {
                    m.setAmount(QUICK_DEFENSE_SENSORS);
                    modRepo.save(m);
                } else if (m.getStat() == ModifierStat.ACQUISITION && m.getAmount() == 1.25) {
                    m.setAmount(QUICK_DEFENSE_ACQUISITION);
                    modRepo.save(m);
                }
            }
        });
    }

    // ---------- Órdenes del destructor ----------

    /** Defensa rápida: blancos más cercanos, fija antes, ve más e intercepta con más probabilidad. */
    private static final double QUICK_DEFENSE_NEAREST = 2.0;   // > 1: activo
    private static final double QUICK_DEFENSE_ACQUISITION = 1.5;
    private static final double QUICK_DEFENSE_INTERCEPTION = 1.2;
    private static final double QUICK_DEFENSE_SENSORS = 1.25;
    /** Escaneo de alta potencia: potencia de los sensores ×1,5, su alcance ×1,3 y firma ×1,15. */
    private static final double SCAN_SENSORS = 1.5;
    private static final double SCAN_SENSOR_RANGE = 1.3;
    private static final double SCAN_SIGNATURE = 1.15;

    /**
     * Órdenes del destructor, con efecto de 2 turnos: Defensa rápida (CD 4) y Escaneo de alta potencia (CD 3). Se crean
     * una vez.
     */
    private void ensureDestroyerOrders(OrderTypeRepository repo, OrderTypeModifierRepository modRepo,
                                       ShipClassRepository classes) {
        tacticalOrder(repo, modRepo, classes, "QUICK_DEFENSE", "Defensa rápida", OrderBehavior.EFFECT,
                "DESTROYER", 2, 4, 0, false, new Object[][] {
                        { ModifierStat.NEAREST_TARGET, QUICK_DEFENSE_NEAREST },
                        { ModifierStat.ACQUISITION, QUICK_DEFENSE_ACQUISITION },
                        { ModifierStat.INTERCEPTION, QUICK_DEFENSE_INTERCEPTION },
                        { ModifierStat.SENSORS, QUICK_DEFENSE_SENSORS } });
        tacticalOrder(repo, modRepo, classes, "HIGH_POWER_SCAN", "Escaneo de alta potencia", OrderBehavior.EFFECT,
                "DESTROYER", 2, 3, 0, false, new Object[][] {
                        { ModifierStat.SENSORS, SCAN_SENSORS },
                        { ModifierStat.SENSOR_RANGE, SCAN_SENSOR_RANGE },
                        { ModifierStat.SIGNATURE, SCAN_SIGNATURE } });
        // Escaneo de largo alcance: potencia ×1,5 a todas las distancias y alcance ×1,3 (antes, ×1,5 / ×1,25 / ×1,1 por
        // zona).
        repo.findByCode("HIGH_POWER_SCAN").ifPresent(o -> {
            List<OrderTypeModifier> mods = modRepo.findByOrderTypeId(o.getId());
            if (mods.stream().noneMatch(m -> m.getStat() == ModifierStat.SENSORS_SAME_ZONE)) {
                return;
            }
            modRepo.deleteAll(mods.stream().filter(m -> m.getStat() != ModifierStat.SIGNATURE).toList());
            modifier(modRepo, o, null, ModifierStat.SENSORS, ModifierOperation.MULTIPLY, SCAN_SENSORS);
            modifier(modRepo, o, null, ModifierStat.SENSOR_RANGE, ModifierOperation.MULTIPLY, SCAN_SENSOR_RANGE);
        });
    }

    // ---------- Nave de apoyo ----------

    /** Bahía de servicio: casco y escudo que repara cada montura por turno (no dispara). */
    private static final double SERVICE_BAY_HULL = 50;
    private static final double SERVICE_BAY_SHIELD = 50;

    /**
     * Nave de apoyo (mediana): repara con sus bahías de servicio al grupo propio más dañado de su zona y, más
     * adelante, dará suministros. Más casco y escudo que las medianas, con un escudo duro, y peor en todo lo demás
     * salvo la firma, muy baja. Armas: 2 antiaéreos y 4 bahías de servicio. Se crea una vez.
     */
    private void ensureSupportShip(ShipClassRepository classes, WeaponRepository weapons,
                                   ShipClassWeaponRepository loadouts) {
        if (weapons.findByCode("SERVICE_BAY").isEmpty()) {
            Weapon w = new Weapon();
            w.setCode("SERVICE_BAY");
            w.setName("Bahía de servicio");
            w.setDamage(0);
            w.setPenetration(0);
            w.setRangeZones(0);
            w.setCooldownTurns(0);
            w.setInterceptable(false);
            w.setMinVisibility(1);
            w.setInterceptCapacity(0);
            w.setRepairHull(SERVICE_BAY_HULL);
            w.setRepairShield(SERVICE_BAY_SHIELD);
            weapons.save(w);
        }
        if (classes.findByCode("SUPPORT_SHIP").isPresent()) {
            return;
        }
        // código, nombre, casco, escudo, regen, blindaje, firma, velocidad, sensores, adquisición
        ship(classes, "SUPPORT_SHIP", "Nave de apoyo", 1560, 900, 140, 20, 18, 50, 60, 0.3);
        ShipClass c = classes.findByCode("SUPPORT_SHIP").orElseThrow();
        c.setSize(ShipSize.MEDIUM);
        c.setSensorType(SensorType.LOW_FREQUENCY);
        c.setMissileDefense(0.15);
        c.setShieldHardness(65);
        classes.save(c);
        loadout(loadouts, classes, weapons, "SUPPORT_SHIP", "ANTI_AIR", 2, "SERVICE_BAY", 2);
    }

    private static final int ENERGY_TRANSFER_COOLDOWN = 2;

    /** Transferir energía pasa de la capital a la nave de apoyo. */
    private void ensureEnergyTransferOnSupportShip(OrderTypeRepository orders, ShipClassRepository classes) {
        // Sin coste de mando y con 2 turnos de enfriamiento (antes, 1 punto de mando y sin enfriamiento).
        orders.findByCode("ENERGY_TRANSFER").filter(t -> t.getCommandPointCost() > 0).ifPresent(t -> {
            t.setCommandPointCost(0);
            t.setCooldownTurns(ENERGY_TRANSFER_COOLDOWN);
            orders.save(t);
        });
        ShipClass support = classes.findByCode("SUPPORT_SHIP").orElse(null);
        OrderType o = orders.findWithClassesByCode("ENERGY_TRANSFER").orElse(null);
        if (support == null || o == null
                || o.getAllowedClasses().stream().anyMatch(c -> c.getId().equals(support.getId()))) {
            return;
        }
        o.getAllowedClasses().removeIf(c -> "CAPITAL".equals(c.getCode()));
        o.getAllowedClasses().add(support);
        orders.save(o);
    }

    /** El bombardeo puede ir hasta 3 zonas adelante. */
    private void ensureBombardRange(OrderTypeRepository orders) {
        orders.findByCode("BOMBARD").ifPresent(bombard -> {
            if (bombard.getMaxZoneOffset() != BOMBARD_MAX_ZONE_OFFSET) {
                bombard.setMaxZoneOffset(BOMBARD_MAX_ZONE_OFFSET);
                orders.save(bombard);
            }
        });
    }

    /** El enfriamiento del bombardeo es el de los torpedos: los dos empiezan al terminar la misión y acaban a la vez. */
    private void ensureBombardCooldownMatchesTorpedo(OrderTypeRepository orders, WeaponRepository weapons) {
        orders.findByCode("BOMBARD").ifPresent(bombard -> weapons.findByCode("TORPEDO").ifPresent(torpedo -> {
            if (bombard.getCooldownTurns() != torpedo.getCooldownTurns()) {
                bombard.setCooldownTurns(torpedo.getCooldownTurns());
                orders.save(bombard);
            }
        }));
    }

    /**
     * Modelo de información por topes: tipo y potencia de sensores de cada clase, todas las armas disparan desde el
     * nivel 1 (posición fijada), el cañón pesado (destructor) llega solo a 2 zonas (con poca eficacia) y el reconocimiento
     * suma 40 en su zona y 25 en la siguiente. Se aplica una vez, mientras alguna clase no tenga tipo de sensores.
     */
    private void ensureInformationModel(ShipClassRepository classes, WeaponRepository weapons,
                                        OrderTypeRepository orders) {
        if (classes.findAll().stream().noneMatch(c -> c.getSensorType() == null)) {
            return;
        }
        for (ShipClass c : classes.findAll()) {
            SensorType type = SENSOR_TYPES.get(c.getCode());
            if (type == null) {
                continue;
            }
            c.setSensorType(type);
            c.setSensors(SENSOR_POWER.get(c.getCode()));
            classes.save(c);
        }
        for (Weapon w : weapons.findAll()) {
            if (w.getMinVisibility() > 1) {
                w.setMinVisibility(1);
                weapons.save(w);
            }
        }
        orders.findByCode("RECON").ifPresent(o -> {
            o.setReconZoneInfo(RECON_ZONE_INFO);
            o.setReconNextZoneInfo(RECON_NEXT_ZONE_INFO);
            orders.save(o);
        });
    }

    /**
     * Revalorización de las naves: casco = 120 × Fibonacci según su papel (1, 2, 8, 13, 34 y 21), escudo según su
     * papel, su regeneración por turno, blindaje y dureza del escudo (0-100). Orden: casco, escudo, regeneración,
     * blindaje, dureza.
     */
    private static final Map<String, int[]> CLASS_DEFENSE = Map.of(
            "LIGHT_FIGHTER", new int[] { 120, 40, 10, 5, 10 },
            "HEAVY_FIGHTER", new int[] { 240, 80, 16, 10, 15 },
            "DESTROYER",     new int[] { 960, 400, 80, 30, 40 },
            "CRUISER",       new int[] { 1560, 700, 100, 50, 55 },
            "BATTLESHIP",    new int[] { 4080, 1300, 120, 90, 70 },
            "CAPITAL",       new int[] { 2520, 2500, 450, 60, 90 });

    /** Daño por impacto y penetración de las armas (al principio números de Fibonacci; ajustados a mano después). */
    private static final Map<String, int[]> WEAPON_DAMAGE = Map.ofEntries(
            Map.entry("AUTOCANNON",        new int[] { 22, 6 }),
            Map.entry("ANTI_AIR",          new int[] { 18, 6 }),
            Map.entry("ASSAULT_CANNON",    new int[] { 33, 10 }),
            Map.entry("LIGHT_MISSILE",     new int[] { 80, 40 }),
            Map.entry("HEAVY_MISSILE",     new int[] { 90, 60 }),
            Map.entry("MEDIUM_CANNON",     new int[] { 45, 25 }),
            Map.entry("SECONDARY_BATTERY", new int[] { 80, 50 }),
            Map.entry("HEAVY_CANNON",      new int[] { 120, 40 }),
            Map.entry("ARTILLERY",         new int[] { 150, 70 }),
            Map.entry("HEAVY_BATTERY",     new int[] { 300, 120 }),
            Map.entry("TORPEDO",           new int[] { 150, 90 }),
            Map.entry("MAIN_BATTERY",      new int[] { 200, 90 }));

    /**
     * Aplica CLASS_DEFENSE y WEAPON_DAMAGE. Se aplica una vez: mientras alguna clase no tenga dureza de escudo (la
     * columna nueva nace a 0), así no pisa ajustes posteriores hechos en la BD.
     */
    private void ensureRevaluation(ShipClassRepository classes, WeaponRepository weapons) {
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
            w.setRangeZones(1);
            weapons.save(w);
        });
    }

    /** Códigos antiguos de armas que ya no coinciden con su nombre → código normalizado. */
    private static final Map<String, String> RENAMED_WEAPON_CODES = Map.of(
            "HEAVY_MISSILE", "TORPEDO",
            "DESTROYER_CANNON", "HEAVY_CANNON",
            "BATTLESHIP_CANNON", "MAIN_BATTERY",
            "CAPITAL_CANNON", "HEAVY_BATTERY");

    /** Códigos antiguos de órdenes (en español) → código normalizado en inglés, como el resto. */
    private static final Map<String, String> RENAMED_ORDER_CODES = Map.of(
            "AVANCE", "ADVANCE",
            "INCURSION", "STRIKE",
            "RETIRADA", "WITHDRAW");

    /**
     * Renombra los códigos antiguos. Va antes que los demás pasos, que buscan por código: si no, crearían duplicados.
     * Las filas se referencian por id, así que las partidas existentes no se ven afectadas. Idempotente.
     */
    private void normalizeCodes(WeaponRepository weapons, OrderTypeRepository orders) {
        RENAMED_WEAPON_CODES.forEach((oldCode, newCode) -> weapons.findByCode(oldCode).ifPresent(w -> {
            if (weapons.findByCode(newCode).isEmpty()) {
                w.setCode(newCode);
                weapons.save(w);
            }
        }));
        RENAMED_ORDER_CODES.forEach((oldCode, newCode) -> orders.findByCode(oldCode).ifPresent(o -> {
            if (orders.findByCode(newCode).isEmpty()) {
                o.setCode(newCode);
                orders.save(o);
            }
        }));
    }

    /**
     * Nombre y recarga (turnos de espera entre disparos) de cada arma. Las de corta distancia de los cazas y el
     * antiaéreo disparan cada turno; las de corta de las naves grandes, cada 2; las de distancia más pesadas, cada 4.
     */
    private static final Map<String, Object[]> WEAPON_NAMES_AND_COOLDOWNS = Map.ofEntries(
            Map.entry("AUTOCANNON",        new Object[] { "Autocañón", 0 }),
            Map.entry("ASSAULT_CANNON",    new Object[] { "Cañón de asalto", 0 }),
            Map.entry("ANTI_AIR",          new Object[] { "Antiaéreo", 0 }),
            Map.entry("MEDIUM_CANNON",     new Object[] { "Cañón medio", 1 }),
            Map.entry("SECONDARY_BATTERY", new Object[] { "Batería secundaria", 1 }),
            Map.entry("LIGHT_MISSILE",     new Object[] { "Misil ligero", 2 }),
            Map.entry("TORPEDO",     new Object[] { "Torpedo", 3 }),
            Map.entry("HEAVY_CANNON",  new Object[] { "Cañón pesado", 1 }),
            Map.entry("ARTILLERY",         new Object[] { "Artillería", 2 }),
            Map.entry("MAIN_BATTERY", new Object[] { "Batería principal", 3 }),
            Map.entry("HEAVY_BATTERY",    new Object[] { "Batería pesada", 1 }));

    /**
     * Aplica WEAPON_NAMES_AND_COOLDOWNS. Se aplica una vez: mientras algún arma conserve un nombre distinto del de la
     * tabla (los nombres antiguos), así no pisa recargas ajustadas después en la BD.
     */
    private void ensureWeaponNamesAndCooldowns(WeaponRepository repo) {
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

    /**
     * Reconocimiento: el jugador elige cuántas naves envía (hasta el 100 %) y si va 1 o 2 zonas adelante. Se aplica
     * una vez, mientras la orden no deje elegir destino.
     */
    private void ensureReconChoice(OrderTypeRepository repo) {
        repo.findByCode("RECON").ifPresent(o -> {
            if (o.getMaxZoneOffset() <= o.getZoneOffset()) {
                o.setMaxZoneOffset(RECON_MAX_ZONE_OFFSET);
                o.setCommitmentPercent(100);
                repo.save(o);
            }
        });
    }

    /**
     * Defensa propia contra misiles (probabilidad máxima, con el misil lanzado desde lejos): los cazas esquivan, los
     * cruceros, acorazados y la capital los derriban. El destructor protege la zona con su antiaéreo. Solo se aplica
     * mientras ninguna clase tenga valor, así no pisa ajustes hechos en la BD.
     */
    private void ensureMissileDefense(ShipClassRepository repo) {
        if (repo.findAll().stream().anyMatch(c -> c.getMissileDefense() > 0)) {
            return;
        }
        Map<String, Double> defense = Map.of(
                "LIGHT_FIGHTER", 0.60,
                "HEAVY_FIGHTER", 0.40,
                "CRUISER", 0.25,
                "BATTLESHIP", 0.25,
                "CAPITAL", 0.50);
        defense.forEach((code, value) -> repo.findByCode(code).ifPresent(c -> {
            c.setMissileDefense(value);
            repo.save(c);
        }));
    }

    /**
     * Órdenes del menú del jugador: por ahora solo las terminadas (Avance, Reconocimiento y Repliegue). Solo se
     * aplica mientras ninguna esté marcada, así se pueden activar otras desde la BD.
     */
    private void ensurePlayerOrders(OrderTypeRepository repo) {
        if (repo.findAll().stream().anyMatch(OrderType::isPlayerSelectable)) {
            return;
        }
        for (String code : PLAYER_ORDER_CODES) {
            repo.findByCode(code).ifPresent(o -> {
                o.setPlayerSelectable(true);
                repo.save(o);
            });
        }
    }

    /**
     * El arma 1 de cada clase es la de corta distancia y la 2 la de distancia. En las clases que lo tenían al revés
     * se intercambian arma y cantidad entre las ranuras (solo mientras la ranura 1 tenga aún el arma de distancia).
     */
    private void ensureLoadoutSlots(ShipClassRepository classes, WeaponRepository weapons,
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

    /** Perfil de disparo de las armas existentes. Solo una vez (mientras la resolución siga a 0, el valor de la BD). */
    private void ensureWeaponProfiles(WeaponRepository repo) {
        for (Weapon w : repo.findAll()) {
            if (w.getResolution() <= 0 && WEAPON_PROFILES.containsKey(w.getCode())) {
                applyProfile(w);
                repo.save(w);
            }
        }
    }

    private static void applyProfile(Weapon w) {
        double[] p = WEAPON_PROFILES.get(w.getCode());
        if (p == null) {
            return;
        }
        w.setResolution(p[0]);
        w.setProjectileSpeed(p[1]);
        w.setTrackingSpeed(p[2]);
        w.setTraverse(p[3]);
        w.setLockThreshold(p[4]);
        w.setRangeZones((int) p[5]);
        w.setPreferredSize(WEAPON_PREFERRED_SIZES.get(w.getCode()));
    }

    /**
     * Sistema de puntería nuevo: perfil de disparo de cada arma (WEAPON_PROFILES) y maniobrabilidad de cada clase
     * (CLASS_MANEUVERABILITY). Se aplica una vez, a las armas sin giro y a las clases sin maniobrabilidad (las columnas
     * nacen a 0). El fuego de apoyo pasa de mejorar la eficacia a 1 zona a mejorar el seguimiento.
     */
    private void ensureAimSystem(ShipClassRepository classes, WeaponRepository weapons,
                                 OrderTypeModifierRepository orderModifiers) {
        for (Weapon w : weapons.findAll()) {
            if (w.getTraverse() <= 0 && WEAPON_PROFILES.containsKey(w.getCode())) {
                applyProfile(w);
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
        for (OrderTypeModifier m : orderModifiers.findAll()) {
            if (m.getStat() == ModifierStat.NEIGHBOR_RANGE) {
                m.setStat(ModifierStat.TRACKING);
                orderModifiers.save(m);
            }
        }
    }

    /**
     * Delación al disparar: información que gana el enemigo sobre el grupo por andanada y su tope. La ganancia sale
     * de la recarga: disparando sin parar, el exceso sobre lo que ya se ve se estabiliza en ganancia / (1 - 0,8^n),
     * con n = recarga + 1 (un 20 % de decaimiento por turno). Corta distancia: unos +10; cañón pesado +14; artillería
     * +25; baterías principal y pesada +30; misiles y torpedos +10. Los cañones delatan hasta identificado (60); los
     * misiles, solo la posición (45).
     */
    private static final Map<String, double[]> WEAPON_REVEAL = Map.ofEntries(
            Map.entry("AUTOCANNON",        new double[] { 2, 60 }),
            Map.entry("ASSAULT_CANNON",    new double[] { 2, 60 }),
            Map.entry("ANTI_AIR",          new double[] { 2, 60 }),
            Map.entry("MEDIUM_CANNON",     new double[] { 4, 60 }),
            Map.entry("SECONDARY_BATTERY", new double[] { 4, 60 }),
            Map.entry("HEAVY_CANNON",      new double[] { 5, 60 }),
            Map.entry("HEAVY_BATTERY",     new double[] { 11, 60 }),
            Map.entry("ARTILLERY",         new double[] { 15, 60 }),
            Map.entry("MAIN_BATTERY",      new double[] { 18, 60 }),
            Map.entry("LIGHT_MISSILE",     new double[] { 5, 45 }),
            Map.entry("HEAVY_MISSILE",     new double[] { 5, 45 }),
            Map.entry("TORPEDO",           new double[] { 6, 45 }));

    /** Aplica WEAPON_REVEAL una vez: mientras ningún arma tenga tope de delación. */
    private void ensureWeaponReveal(WeaponRepository repo) {
        List<Weapon> all = repo.findAll();
        if (all.stream().anyMatch(w -> w.getRevealCap() > 0)) {
            return;
        }
        for (Weapon w : all) {
            double[] v = WEAPON_REVEAL.get(w.getCode());
            if (v != null) {
                w.setRevealGain(v[0]);
                w.setRevealCap(v[1]);
                repo.save(w);
            }
        }
    }

    // Bombardeo: sigilo como el reconocimiento; fija el blanco tres veces más rápido para torpedear en su único turno.
    private static final double BOMBARD_DETECTION_FACTOR = 0.9;
    private static final double BOMBARD_SIGNATURE_MULTIPLIER = 0.7;
    /** Solo en destino: con la posición fijada torpedea un destructor en su único turno; un caza ligero, apenas. */
    private static final double BOMBARD_ACQUISITION_MULTIPLIER = 2.5;
    private static final int RECON_COOLDOWN_TURNS = 1;
    /** Reconocimiento en destino: potencia y alcance de los sensores ×1,5. */
    private static final double RECON_SENSORS = 1.5;
    private static final double RECON_SENSOR_RANGE = 1.5;
    private static final int BOMBARD_MAX_ZONE_OFFSET = 3;

    /**
     * Bombardeo (caza pesado): va de 1 a 3 zonas adelante sin dejarse ver (encubierto en la ida y la vuelta), pasa un
     * turno en destino atacando y vuelve. Si lo detectan de camino, devuelve el fuego y se retira.
     */
    private void ensureBombardOrder(OrderTypeRepository repo, OrderTypeModifierRepository modRepo,
                                    ShipClassRepository classes) {
        if (repo.existsByCode("BOMBARD")) {
            ensureCovertMissionTuning(repo, modRepo);
            return;
        }
        OrderType o = new OrderType();
        o.setCode("BOMBARD");
        o.setName("Bombardeo");
        o.setBehavior(OrderBehavior.STANDARD);
        o.setMovementMode(MovementMode.TRANSIT);
        o.setCommitmentPercent(100);
        o.setDurationTurns(1);
        o.setCooldownTurns(3);
        o.setZoneOffset(1);
        o.setMaxZoneOffset(BOMBARD_MAX_ZONE_OFFSET);
        o.setAutoReturn(true);
        o.setInRandomPool(false);
        o.setCovert(true);
        o.setCovertStrike(true);
        o.setDetectionFactor(BOMBARD_DETECTION_FACTOR);
        o.setPlayerSelectable(true);
        classes.findByCode("HEAVY_FIGHTER").ifPresent(sc -> o.getAllowedClasses().add(sc));
        OrderType saved = repo.save(o);
        modifier(modRepo, saved, null, ModifierStat.SIGNATURE, ModifierOperation.MULTIPLY, BOMBARD_SIGNATURE_MULTIPLIER);
        modifier(modRepo, saved, null, ModifierStat.ACQUISITION, ModifierOperation.MULTIPLY,
                BOMBARD_ACQUISITION_MULTIPLIER).setOnStation(true);
        ensureCovertMissionTuning(repo, modRepo);
    }

    /**
     * Ajuste de las misiones encubiertas: el reconocimiento con enfriamiento 1 y sin la mitad de daño; el bombardeo
     * con firma ×0,7, sigilo 0,9 y la adquisición ×2,5 solo en destino. Idempotente.
     */
    private void ensureCovertMissionTuning(OrderTypeRepository repo, OrderTypeModifierRepository modRepo) {
        repo.findByCode("RECON").ifPresent(recon -> {
            if (recon.getCooldownTurns() != RECON_COOLDOWN_TURNS) {
                recon.setCooldownTurns(RECON_COOLDOWN_TURNS);
                repo.save(recon);
            }
            modRepo.findByOrderTypeId(recon.getId()).stream()
                    .filter(m -> m.getStat() == ModifierStat.DAMAGE)
                    .forEach(modRepo::delete);
            // En destino, sensores más potentes y de más alcance.
            if (modRepo.findByOrderTypeId(recon.getId()).stream()
                    .noneMatch(m -> m.getStat() == ModifierStat.SENSOR_RANGE)) {
                for (OrderTypeModifier m : List.of(
                        modifier(modRepo, recon, null, ModifierStat.SENSORS, ModifierOperation.MULTIPLY, RECON_SENSORS),
                        modifier(modRepo, recon, null, ModifierStat.SENSOR_RANGE, ModifierOperation.MULTIPLY,
                                RECON_SENSOR_RANGE))) {
                    m.setOnStation(true);
                    modRepo.save(m);
                }
            }
        });
        repo.findByCode("BOMBARD").ifPresent(bombard -> {
            if (bombard.getDetectionFactor() != BOMBARD_DETECTION_FACTOR) {
                bombard.setDetectionFactor(BOMBARD_DETECTION_FACTOR);
                repo.save(bombard);
            }
            for (OrderTypeModifier m : modRepo.findByOrderTypeId(bombard.getId())) {
                boolean changed = false;
                if (m.getStat() == ModifierStat.SIGNATURE && m.getAmount() != BOMBARD_SIGNATURE_MULTIPLIER) {
                    m.setAmount(BOMBARD_SIGNATURE_MULTIPLIER);
                    changed = true;
                }
                if (m.getStat() == ModifierStat.ACQUISITION
                        && (m.getAmount() != BOMBARD_ACQUISITION_MULTIPLIER || !m.isOnStation())) {
                    m.setAmount(BOMBARD_ACQUISITION_MULTIPLIER);
                    m.setOnStation(true);
                    changed = true;
                }
                if (changed) {
                    modRepo.save(m);
                }
            }
        });
    }

    /** Tamaño de cada clase (lo que se ve con poca información y cuánto se pierde de ella al retroceder). */
    private void ensureShipSizes(ShipClassRepository repo) {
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

    /**
     * Reconocimiento: suma información por turno mientras está en destino (2 turnos). Solo se aplica una vez
     * (mientras reconZoneInfo siga a 0), así no pisa ajustes posteriores hechos en la BD.
     */
    private void ensureReconInfo(OrderTypeRepository repo) {
        repo.findByCode("RECON").ifPresent(o -> {
            if (o.getReconZoneInfo() <= 0) {
                o.setReconZoneInfo(RECON_ZONE_INFO);
                o.setReconNextZoneInfo(RECON_NEXT_ZONE_INFO);
                o.setDurationTurns(RECON_DURATION_TURNS);
                repo.save(o);
            }
        });
    }

    /**
     * Reconocimiento encubierto: no inicia ataques, fracasa si lo detectan y cuesta detectarlo. Se aplica una vez
     * (mientras no sea encubierta). El compromiso pasa de 20 a 25 %: 20 no es una de las opciones (25/50/75/100),
     * así que la orden nunca se podía elegir.
     */
    private void ensureReconCovert(OrderTypeRepository repo) {
        repo.findByCode("RECON").ifPresent(o -> {
            if (!o.isCovert()) {
                o.setCovert(true);
                o.setDetectionFactor(RECON_DETECTION_FACTOR);
                o.setCommitmentPercent(Math.max(o.getCommitmentPercent(), 25));
                repo.save(o);
            }
        });
    }

    /**
     * Reconocimiento más fuerte (60 en su zona y 40 en la siguiente por turno) y más evasión para los cazas (ligero 60,
     * pesado 45). Solo cambia los valores que siguen siendo los anteriores, así no pisa ajustes hechos en la BD.
     */
    private void ensureReconAndFighterBoost(OrderTypeRepository orderRepo, ShipClassRepository classRepo) {
        orderRepo.findByCode("RECON").ifPresent(o -> {
            boolean old = o.getReconZoneInfo() == OLD_RECON_ZONE_INFO && o.getReconNextZoneInfo() == OLD_RECON_NEXT_ZONE_INFO;
            boolean previous = o.getReconZoneInfo() == PREVIOUS_RECON_ZONE_INFO
                    && o.getReconNextZoneInfo() == PREVIOUS_RECON_NEXT_ZONE_INFO;
            if (old || previous) {
                o.setReconZoneInfo(RECON_ZONE_INFO);
                o.setReconNextZoneInfo(RECON_NEXT_ZONE_INFO);
                orderRepo.save(o);
            }
        });
    }

    /**
     * Cazas más evasivos (ligero 60 -> 70, pesado 45 -> 55) y un solo misil ligero por caza ligero (antes 2; el torpedo
     * del caza pesado ya era 1). Solo cambia los valores que siguen siendo los anteriores.
     */
    private void ensureFighterEvasionAndSingleMissile(ShipClassRepository classRepo, ShipClassWeaponRepository loadoutRepo,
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

    /** Escudos más pequeños y con menos regeneración: { escudo anterior, nuevo, regeneración anterior, nueva }. */
    private static final Map<String, int[]> SHIELD_NERF = Map.of(
            "LIGHT_FIGHTER", new int[] { 60, 40, 15, 10 },
            "HEAVY_FIGHTER", new int[] { 120, 80, 24, 16 },
            "DESTROYER",     new int[] { 600, 400, 120, 80 },
            "CRUISER",       new int[] { 1000, 700, 150, 100 },
            "BATTLESHIP",    new int[] { 1800, 1300, 180, 120 },
            "CAPITAL",       new int[] { 3600, 2500, 720, 450 });

    /** Aplica SHIELD_NERF solo a los valores que siguen siendo los anteriores (no pisa ajustes hechos en la BD). */
    private void ensureShieldNerf(ShipClassRepository repo) {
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

    /** Órdenes de la capital (de ataque y de evasión): ×1,5 a todo el bando durante 3 turnos. */
    private static final double CAPITAL_ORDER_BONUS = 1.5;
    private static final int CAPITAL_ORDER_TURNS = 3;

    /** Lleva las órdenes de la capital ya creadas a CAPITAL_ORDER_BONUS y CAPITAL_ORDER_TURNS. Idempotente. */
    private static final String ATTACK_TACTICS_NAME = "Tácticas de ataque";
    private static final String DEFENSE_TACTICS_NAME = "Tácticas defensivas";
    /** Tácticas defensivas: las bahías de servicio reparan el doble de veces por turno (cadencia ×0,5). */
    private static final double DEFENSE_TACTICS_SERVICE_CADENCE = 0.5;

    private void ensureCapitalOrders(OrderTypeRepository repo, OrderTypeModifierRepository modRepo) {
        // La Orden de evasión pasa a llamarse Tácticas defensivas y además acelera las bahías de servicio.
        repo.findByCode("EVASION_ORDER").filter(o -> "Orden de evasión".equals(o.getName())).ifPresent(o -> {
            o.setName(DEFENSE_TACTICS_NAME);
            repo.save(o);
            if (modRepo.findByOrderTypeId(o.getId()).stream()
                    .noneMatch(m -> m.getStat() == ModifierStat.SERVICE_CADENCE)) {
                modifier(modRepo, o, null, ModifierStat.SERVICE_CADENCE, ModifierOperation.MULTIPLY,
                        DEFENSE_TACTICS_SERVICE_CADENCE);
            }
        });
        // La Orden de ataque pasa a llamarse Tácticas de ataque.
        repo.findByCode("ATTACK_ORDER").filter(o -> "Orden de ataque".equals(o.getName())).ifPresent(o -> {
            o.setName(ATTACK_TACTICS_NAME);
            repo.save(o);
        });
        for (String code : List.of("ATTACK_ORDER", "EVASION_ORDER")) {
            repo.findByCode(code).ifPresent(o -> {
                if (o.getDurationTurns() != CAPITAL_ORDER_TURNS) {
                    o.setDurationTurns(CAPITAL_ORDER_TURNS);
                    repo.save(o);
                }
                for (OrderTypeModifier m : modRepo.findByOrderTypeId(o.getId())) {
                    if ((m.getStat() == ModifierStat.ACCURACY || m.getStat() == ModifierStat.EVASION)
                            && m.getAmount() != CAPITAL_ORDER_BONUS) {
                        m.setAmount(CAPITAL_ORDER_BONUS);
                        modRepo.save(m);
                    }
                }
            });
        }
    }

    /**
     * Órdenes tácticas sin movimiento: artillería (crucero), atraer el fuego (acorazado), orden de ataque, orden de
     * evasión y transferir energía (capital). Se crean una vez cada una.
     */
    private void ensureTacticalOrders(OrderTypeRepository repo, OrderTypeModifierRepository modRepo,
                                      ShipClassRepository classes) {
        tacticalOrder(repo, modRepo, classes, "BARRAGE", MOBILE_ARTILLERY_NAME, OrderBehavior.BARRAGE, "CRUISER",
                1, 3, 0, false, new Object[][] { { ModifierStat.REVEAL, 0.75 },
                        { ModifierStat.INFO_LOSS, MOBILE_ARTILLERY_INFO_LOSS } });
        tacticalOrder(repo, modRepo, classes, "DRAW_FIRE", "Atraer el fuego", OrderBehavior.EFFECT, "BATTLESHIP",
                2, 4, 0, false, new Object[][] { { ModifierStat.CADENCE, DRAW_FIRE_CADENCE } });
        // Atraer el fuego: marcha 100 % y cadencia ×0,5 (antes: delación ×2 y regeneración de escudo ×1,25).
        repo.findByCode("DRAW_FIRE").filter(o -> o.getThrottle() == 0).ifPresent(o -> {
            modRepo.deleteAll(modRepo.findByOrderTypeId(o.getId()));
            modifier(modRepo, o, null, ModifierStat.CADENCE, ModifierOperation.MULTIPLY, DRAW_FIRE_CADENCE);
            o.setThrottle(DRAW_FIRE_THROTTLE);
            repo.save(o);
        });
        tacticalOrder(repo, modRepo, classes, "ATTACK_ORDER", ATTACK_TACTICS_NAME, OrderBehavior.EFFECT, "CAPITAL",
                CAPITAL_ORDER_TURNS, 12, 2, true, new Object[][] { { ModifierStat.ACCURACY, CAPITAL_ORDER_BONUS } });
        tacticalOrder(repo, modRepo, classes, "EVASION_ORDER", DEFENSE_TACTICS_NAME, OrderBehavior.EFFECT, "CAPITAL",
                CAPITAL_ORDER_TURNS, 12, 2, true, new Object[][] { { ModifierStat.EVASION, CAPITAL_ORDER_BONUS },
                        { ModifierStat.SERVICE_CADENCE, DEFENSE_TACTICS_SERVICE_CADENCE } });
        ensureCapitalOrders(repo, modRepo);
        tacticalOrder(repo, modRepo, classes, "ENERGY_TRANSFER", "Transferir energía", OrderBehavior.ENERGY_TRANSFER,
                "CAPITAL", 1, ENERGY_TRANSFER_COOLDOWN, 0, false, new Object[0][]);
        // Superioridad aérea: en destino, sensores y adquisición ×1,5.
        tacticalOrder(repo, modRepo, classes, "AIR_SUPERIORITY", "Superioridad aérea", OrderBehavior.EFFECT,
                "LIGHT_FIGHTER", 1, 2, 0, false, new Object[][] { { ModifierStat.SENSORS, AIR_SUPERIORITY_SENSORS },
                        { ModifierStat.ACQUISITION, AIR_SUPERIORITY_ACQUISITION } });
        // Misión: zona objetivo de la suya a 2 adelante, combate normal en el viaje, 1 turno allí con las bonificaciones y
        // vuelta con los postquemadores, combatiendo.
        repo.findByCode("AIR_SUPERIORITY").filter(o -> !o.isModifiersOnStation()).ifPresent(o -> {
            o.setBehavior(OrderBehavior.STANDARD);
            o.setMovementMode(MovementMode.ADVANCE);
            o.setZoneOffset(0);
            o.setMaxZoneOffset(2);
            o.setDurationTurns(1);
            o.setAutoReturn(true);
            o.setModifiersOnStation(true);
            repo.save(o);
        });
        // Viaja al 100 % de marcha y en destino solo gana sensores y adquisición (antes: detección cercana ×2 y solo
        // disparaba a su zona).
        repo.findByCode("AIR_SUPERIORITY").filter(o -> o.getThrottle() == 0).ifPresent(o -> {
            modRepo.deleteAll(modRepo.findByOrderTypeId(o.getId()));
            modifier(modRepo, o, null, ModifierStat.SENSORS, ModifierOperation.MULTIPLY, AIR_SUPERIORITY_SENSORS);
            modifier(modRepo, o, null, ModifierStat.ACQUISITION, ModifierOperation.MULTIPLY,
                    AIR_SUPERIORITY_ACQUISITION);
            o.setThrottle(AIR_SUPERIORITY_THROTTLE);
            repo.save(o);
        });
    }

    /** modifiers: pares { ModifierStat, multiplicador }. */
    private void tacticalOrder(OrderTypeRepository repo, OrderTypeModifierRepository modRepo,
                               ShipClassRepository classes, String code, String name, OrderBehavior behavior,
                               String classCode, int durationTurns, int cooldownTurns, int commandPoints,
                               boolean sideWide, Object[][] modifiers) {
        if (repo.existsByCode(code)) {
            return;
        }
        OrderType o = new OrderType();
        o.setCode(code);
        o.setName(name);
        o.setBehavior(behavior);
        o.setCommitmentPercent(100);
        o.setDurationTurns(durationTurns);
        o.setCooldownTurns(cooldownTurns);
        o.setZoneOffset(0);
        o.setAutoReturn(false);
        o.setInRandomPool(false);
        o.setPlayerSelectable(true);
        o.setCommandPointCost(commandPoints);
        o.setSideWide(sideWide);
        classes.findByCode(classCode).ifPresent(sc -> o.getAllowedClasses().add(sc));
        OrderType saved = repo.save(o);
        for (Object[] m : modifiers) {
            modifier(modRepo, saved, null, (ModifierStat) m[0], ModifierOperation.MULTIPLY, (Double) m[1]);
        }
    }

    /** Patrullas de combate: velocidad (propulsores) moderada y potencia de los sensores leve. */
    private static final double COMBAT_PATROLS_SPEED = 1.15;
    private static final double COMBAT_PATROLS_SENSORS = 1.10;
    private static final String COMBAT_PATROLS_NAME = "Patrullas de combate";
    private static final String COMBAT_PATROLS_DESCRIPTION =
            "Todos los grupos van más rápido (velocidad ×1,15, que también les hace algo más ágiles) "
                    + "y sus sensores ganan algo de potencia (×1,1).";

    /**
     * Estrategia base (la de por defecto, gratis): Patrullas de combate. Se crea una vez.
     */
    private void ensureBaseStrategy(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo) {
        if (repo.existsByCode("COMBAT_PATROLS")) {
            return;
        }
        StrategyType t = new StrategyType();
        t.setCode("COMBAT_PATROLS");
        t.setName(COMBAT_PATROLS_NAME);
        t.setDescription(COMBAT_PATROLS_DESCRIPTION);
        t.setCommandCost(0);
        t.setDurationTurns(4);
        t.setDefaultStrategy(true);
        StrategyType saved = repo.save(t);
        combatPatrolsModifiers(modRepo, saved);
    }

    /**
     * La antigua estrategia base, Toma de posiciones (evasión y exposición ×1,1), pasa a ser Patrullas de combate:
     * se conserva la fila (los bandos que la tienen elegida la siguen teniendo) y se cambian su código, su nombre,
     * su descripción y sus modificadores.
     */
    private void ensureCombatPatrols(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo) {
        repo.findByCode("TAKE_POSITIONS").ifPresent(t -> {
            t.setCode("COMBAT_PATROLS");
            t.setName(COMBAT_PATROLS_NAME);
            t.setDescription(COMBAT_PATROLS_DESCRIPTION);
            StrategyType saved = repo.save(t);
            modRepo.deleteAll(modRepo.findByStrategyTypeId(saved.getId()));
            combatPatrolsModifiers(modRepo, saved);
        });
    }

    private void combatPatrolsModifiers(StrategyTypeModifierRepository modRepo, StrategyType type) {
        strategyModifier(modRepo, type, ModifierStat.SPEED, COMBAT_PATROLS_SPEED);
        strategyModifier(modRepo, type, ModifierStat.SENSORS, COMBAT_PATROLS_SENSORS);
    }

    /** Disparos concentrados: el doble de naves hace fuego focalizado (la mitad del grupo en vez de una cuarta parte). */
    private static final double FOCUSED_FIRE_FACTOR = 2.0;
    private static final String FOCUSED_FIRE_NAME = "Disparos concentrados";
    private static final String FOCUSED_FIRE_DESCRIPTION =
            "El doble de naves de cada grupo concentra su fuego (la mitad del grupo en vez de una cuarta parte): "
                    + "más naves enemigas destruidas, a cambio de más daño perdido al sobrar.";

    /**
     * Disparos concentrados (antes Eliminación de objetivos, con precisión ×1,15, velocidad ×1,2 y evasión ×0,9):
     * se conserva la fila y se cambian su código, nombre, descripción y modificadores; si no existe, se crea.
     */
    private void ensureFocusedFire(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo) {
        StrategyType t = repo.findByCode("TARGET_ELIMINATION").orElse(null);
        if (t == null) {
            if (repo.existsByCode("FOCUSED_FIRE")) {
                return;
            }
            t = new StrategyType();
            t.setCommandCost(0);
            t.setDurationTurns(4);
        }
        t.setCode("FOCUSED_FIRE");
        t.setName(FOCUSED_FIRE_NAME);
        t.setDescription(FOCUSED_FIRE_DESCRIPTION);
        StrategyType saved = repo.save(t);
        if (saved.getId() != null) {
            modRepo.deleteAll(modRepo.findByStrategyTypeId(saved.getId()));
        }
        strategyModifier(modRepo, saved, ModifierStat.FOCUS_FIRE, FOCUSED_FIRE_FACTOR);
    }

    /** Maniobras evasivas: más maniobrabilidad (la evasión multiplica la agilidad = velocidad × maniobrabilidad). */
    private static final double EVASIVE_MANEUVERS_EVASION = 1.3;
    private static final String EVASIVE_MANEUVERS_DESCRIPTION =
            "Todos los grupos maniobran mejor (maniobrabilidad ×1,3): esquivan más los disparos.";

    /**
     * Maniobras evasivas tenía evasión ×1,2 y pérdida de información enemiga ×1,5; ahora solo aumenta la evasión
     * (maniobrabilidad ×1,3). Se convierte la fila antigua, reconocible por su modificador INFO_LOSS.
     */
    private void ensureEvasiveManeuvers(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo) {
        repo.findByCode("EVASIVE_MANEUVERS").ifPresent(t -> {
            List<StrategyTypeModifier> mods = modRepo.findByStrategyTypeId(t.getId());
            if (mods.stream().noneMatch(m -> m.getStat() == ModifierStat.INFO_LOSS)) {
                return;
            }
            t.setDescription(EVASIVE_MANEUVERS_DESCRIPTION);
            repo.save(t);
            modRepo.deleteAll(mods);
            strategyModifier(modRepo, t, ModifierStat.EVASION, EVASIVE_MANEUVERS_EVASION);
        });
    }

    /** Apuntar y disparar: las computadoras de tiro fijan sus blancos más rápido. */
    private static final double AIM_AND_FIRE_ACQUISITION = 1.5;
    private static final String AIM_AND_FIRE_DESCRIPTION =
            "Todos los grupos apuntan más rápido (adquisición ×1,5): sus armas fijan los blancos antes y disparan antes.";

    /**
     * Apuntar y disparar tenía adquisición ×1,25, seguimiento ×1,25 y evasión ×0,9; ahora solo aumenta la adquisición
     * (×1,5). Se convierte la fila antigua, reconocible por su modificador TRACKING.
     */
    private void ensureAimAndFire(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo) {
        repo.findByCode("AIM_AND_FIRE").ifPresent(t -> {
            List<StrategyTypeModifier> mods = modRepo.findByStrategyTypeId(t.getId());
            if (mods.stream().noneMatch(m -> m.getStat() == ModifierStat.TRACKING)) {
                return;
            }
            t.setDescription(AIM_AND_FIRE_DESCRIPTION);
            repo.save(t);
            modRepo.deleteAll(mods);
            strategyModifier(modRepo, t, ModifierStat.ACQUISITION, AIM_AND_FIRE_ACQUISITION);
        });
    }

    /** Resto de estrategias (gratis, como todas). Se crean una vez cada una. */
    private void ensureStrategies(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo) {
        strategy(repo, modRepo, "EVASIVE_MANEUVERS", "Maniobras evasivas", EVASIVE_MANEUVERS_DESCRIPTION, 0,
                new Object[][] { { ModifierStat.EVASION, EVASIVE_MANEUVERS_EVASION } });
        strategy(repo, modRepo, "AIM_AND_FIRE", "Apuntar y disparar", AIM_AND_FIRE_DESCRIPTION, 0,
                new Object[][] { { ModifierStat.ACQUISITION, AIM_AND_FIRE_ACQUISITION } });
    }

    /** Las estrategias no cuestan puntos de mando. */
    private void ensureFreeStrategies(StrategyTypeRepository repo) {
        repo.findAll().stream().filter(t -> t.getCommandCost() != 0).forEach(t -> {
            t.setCommandCost(0);
            repo.save(t);
        });
    }

    /** modifiers: pares { ModifierStat, multiplicador }. */
    private void strategy(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo, String code,
                          String name, String description, int cost, Object[][] modifiers) {
        if (repo.existsByCode(code)) {
            return;
        }
        StrategyType t = new StrategyType();
        t.setCode(code);
        t.setName(name);
        t.setDescription(description);
        t.setCommandCost(cost);
        t.setDurationTurns(4);
        StrategyType saved = repo.save(t);
        for (Object[] m : modifiers) {
            strategyModifier(modRepo, saved, (ModifierStat) m[0], (Double) m[1]);
        }
    }

    private void strategyModifier(StrategyTypeModifierRepository repo, StrategyType type, ModifierStat stat,
                                  double amount) {
        StrategyTypeModifier m = new StrategyTypeModifier();
        m.setStrategyType(type);
        m.setStat(stat);
        m.setOperation(ModifierOperation.MULTIPLY);
        m.setAmount(amount);
        repo.save(m);
    }

    private void ensureStructuralOrders(OrderTypeRepository repo) {
        repo.findByCode("HOLD").ifPresent(o -> { o.setBehavior(OrderBehavior.HOLD); o.setPlayerSelectable(true); repo.save(o); });
        repo.findByCode("FALL_BACK").ifPresent(o -> { o.setBehavior(OrderBehavior.FALL_BACK); repo.save(o); });

        if (!repo.existsByCode("REINFORCE")) {
            OrderType r = new OrderType();
            r.setCode("REINFORCE");
            r.setName("Reforzar");
            r.setBehavior(OrderBehavior.REINFORCE);
            r.setCommitmentPercent(100);
            r.setDurationTurns(1);
            r.setCooldownTurns(0);
            r.setAutoReturn(false);
            r.setInRandomPool(false);   // necesita un grupo destino, nunca sale al azar
            repo.save(r);
        }
        // Retirada: cancela una misión en curso y vuelve, sin disparar, a la zona anterior a su origen. Es la única
        // orden que admite un grupo en misión; sin enfriamiento.
        if (!repo.existsByCode("WITHDRAW")) {
            OrderType w = new OrderType();
            w.setCode("WITHDRAW");
            w.setName("Retirada");
            w.setBehavior(OrderBehavior.WITHDRAW);
            w.setCommitmentPercent(100);
            w.setDurationTurns(0);
            w.setCooldownTurns(0);
            w.setZoneOffset(-1);
            w.setAutoReturn(false);
            w.setInRandomPool(false);
            w.setPlayerSelectable(true);
            repo.save(w);
        }
        // Mantener posición y Reforzar están siempre en el menú del jugador.
        repo.findByCode("REINFORCE").filter(o -> !o.isPlayerSelectable()).ifPresent(o -> {
            o.setPlayerSelectable(true);
            repo.save(o);
        });
    }

    /**
     * Avance: cambia la posición del grupo una zona hacia el enemigo (hasta la reserva enemiga). Cualquier clase,
     * sin cooldown, sin estancia (queda libre al llegar). Viaja con la marcha que elige el jugador al dar la orden (60,
     * 80 o 100 % o los postquemadores: speedChoice) y combate con normalidad (antes, precisión ×0,9 y EXPOSURE ×1,15).
     */
    private void ensureAdvanceOrder(OrderTypeRepository repo, OrderTypeModifierRepository modRepo) {
        if (repo.existsByCode("ADVANCE")) {
            repo.findByCode("ADVANCE").filter(a -> !a.isSpeedChoice()).ifPresent(a -> {
                a.setSpeedChoice(true);
                repo.save(a);
                modRepo.deleteAll(modRepo.findByOrderTypeId(a.getId()));
            });
            return;
        }
        OrderType o = new OrderType();
        o.setCode("ADVANCE");
        o.setName("Avance");
        o.setBehavior(OrderBehavior.STANDARD);
        o.setMovementMode(MovementMode.ADVANCE);
        o.setCommitmentPercent(100);
        o.setDurationTurns(0);
        o.setCooldownTurns(0);
        o.setZoneOffset(1);
        o.setAutoReturn(false);
        o.setInRandomPool(false);   // el bot no lo usa hasta que se diseñe su IA
        o.setSpeedChoice(true);
        repo.save(o);
    }

    // ---------- Zonas ----------

    private void seedZones(BattleZoneRepository repo) {
        if (repo.count() > 0) {
            return;
        }
        // eje, código, nombre, unidades desde la anterior, penalización de alcance
        zone(repo, 0, "A_RESERVE", "Reserva (atacante)", 0, 1);
        zone(repo, 1, "A_REAR", "Retaguardia (atacante)", 100, 0);
        zone(repo, 2, "A_LINE", "Línea (atacante)", 100, 0);
        zone(repo, 3, "A_FRONT", "Frente (atacante)", 150, 0);
        zone(repo, 4, "NO_MANS_LAND", "Tierra de nadie", 200, 0);
        zone(repo, 5, "B_FRONT", "Frente (defensor)", 200, 0);
        zone(repo, 6, "B_LINE", "Línea (defensor)", 150, 0);
        zone(repo, 7, "B_REAR", "Retaguardia (defensor)", 100, 0);
        zone(repo, 8, "B_RESERVE", "Reserva (defensor)", 100, 1);
    }

    private void zone(BattleZoneRepository repo, int axis, String code, String name, int units, int penalty) {
        BattleZone z = new BattleZone();
        z.setAxisIndex(axis);
        z.setCode(code);
        z.setName(name);
        z.setTravelUnitsFromPrevious(units);
        z.setReachPenalty(penalty);
        repo.save(z);
    }

    // ---------- Armas ----------

    private void seedWeapons(WeaponRepository repo) {
        // código, nombre, daño, penetración, precisión, alcance, cooldown, interceptable, visMin, intercepción
        // (resolución, seguimiento, umbral de fijación, tamaño preferido y alcances: WEAPON_PROFILES y siguientes)
        // Cooldown por arma y en turnos: el arma de corta distancia (ranura 1) dispara cada turno (0) y la de
        // distancia (ranura 2) recarga 1-2 turnos. Cada ranura del grupo lleva su propio turno de recarga.
        weapon(repo, "AUTOCANNON", "Autocañón", 21, 4, 0, 0, false, 2, 0);
        weapon(repo, "LIGHT_MISSILE", "Misil ligero", 89, 30, 1, 2, true, 2, 0);
        weapon(repo, "ASSAULT_CANNON", "Cañón de asalto", 34, 10, 1, 0, false, 2, 0);
        weapon(repo, "TORPEDO", "Torpedo", 377, 90, 1, 3, true, 2, 0);
        weapon(repo, "ANTI_AIR", "Antiaéreo", 21, 5, 0, 0, false, 2, 1);
        weapon(repo, "HEAVY_CANNON", "Cañón pesado", 144, 40, 2, 1, false, 2, 0);
        weapon(repo, "ARTILLERY", "Artillería", 233, 70, 4, 2, false, 1, 0);
        weapon(repo, "MEDIUM_CANNON", "Cañón medio", 55, 25, 1, 1, false, 2, 0);
        weapon(repo, "MAIN_BATTERY", "Batería principal", 610, 120, 4, 3, false, 1, 0);
        weapon(repo, "SECONDARY_BATTERY", "Batería secundaria", 55, 25, 1, 1, false, 2, 0);
        weapon(repo, "HEAVY_BATTERY", "Batería pesada", 233, 70, 4, 1, false, 1, 0);
    }

    private void weapon(WeaponRepository repo, String code, String name, double damage, double penetration,
                        int range, int cooldown, boolean interceptable,
                        int minVisibility, int interceptCapacity) {
        Weapon w = new Weapon();
        w.setCode(code);
        w.setName(name);
        w.setDamage(damage);
        w.setPenetration(penetration);
        w.setRangeZones(range);
        w.setCooldownTurns(cooldown);
        w.setInterceptable(interceptable);
        w.setMinVisibility(minVisibility);
        w.setInterceptCapacity(interceptCapacity);
        applyProfile(w);
        repo.save(w);
    }

    // ---------- Clases de nave ----------

    private void seedClasses(ShipClassRepository repo) {
        // código, nombre, casco, escudo, regen, blindaje, evasión, firma, velocidad, sensores, adquisición
        ship(repo, "LIGHT_FIGHTER", "Caza ligero", 120, 60, 15, 5, 10, 150, 20, 0.6);
        ship(repo, "HEAVY_FIGHTER", "Caza pesado", 240, 120, 24, 10, 15, 120, 20, 0.5);
        ship(repo, "DESTROYER", "Destructor", 960, 600, 120, 30, 30, 80, 40, 0.5);
        ship(repo, "CRUISER", "Crucero", 1560, 1000, 150, 50, 50, 60, 50, 0.4);
        ship(repo, "BATTLESHIP", "Acorazado", 4080, 1800, 180, 90, 100, 40, 40, 0.25);
        ship(repo, "CAPITAL", "Capital", 2520, 3600, 720, 60, 80, 50, 80, 0.4);
    }

    private void ship(ShipClassRepository repo, String code, String name, int hull, int shield, int shieldRegen,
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
        s.setSensors(sensors);
        if ("CAPITAL".equals(code)) {
            s.setCommandRadius(2);
        }
        repo.save(s);
    }

    // ---------- Armas por clase ----------

    private void seedLoadouts(ShipClassWeaponRepository repo, ShipClassRepository classes, WeaponRepository weapons) {
        loadout(repo, classes, weapons, "LIGHT_FIGHTER", "AUTOCANNON", 2, "LIGHT_MISSILE", 1);
        loadout(repo, classes, weapons, "HEAVY_FIGHTER", "ASSAULT_CANNON", 2, "TORPEDO", 1);
        loadout(repo, classes, weapons, "DESTROYER", "ANTI_AIR", 4, "HEAVY_CANNON", 2);
        loadout(repo, classes, weapons, "CRUISER", "MEDIUM_CANNON", 2, "ARTILLERY", 4);
        loadout(repo, classes, weapons, "BATTLESHIP", "SECONDARY_BATTERY", 4, "MAIN_BATTERY", 3);
        loadout(repo, classes, weapons, "CAPITAL", "SECONDARY_BATTERY", 4, "HEAVY_BATTERY", 2);
    }

    private void loadout(ShipClassWeaponRepository repo, ShipClassRepository classes, WeaponRepository weapons,
                         String classCode, String weapon1, int mounts1, String weapon2, int mounts2) {
        ShipClass sc = classes.findByCode(classCode).orElseThrow();
        slot(repo, sc, 1, weapons.findByCode(weapon1).orElseThrow(), mounts1);
        slot(repo, sc, 2, weapons.findByCode(weapon2).orElseThrow(), mounts2);
    }

    private void slot(ShipClassWeaponRepository repo, ShipClass sc, int slot, Weapon weapon, int mounts) {
        ShipClassWeapon scw = new ShipClassWeapon();
        scw.setShipClass(sc);
        scw.setSlot(slot);
        scw.setWeapon(weapon);
        scw.setMounts(mounts);
        repo.save(scw);
    }

    // ---------- Órdenes (placeholders, se irán ampliando) ----------

    private void seedOrders(OrderTypeRepository repo, OrderTypeModifierRepository modRepo, ShipClassRepository classes) {
        Map<String, ShipClass> byCode = new java.util.HashMap<>();
        classes.findAll().forEach(c -> byCode.put(c.getCode(), c));

        // Mantener posición: orden predeterminada neutra, cualquier clase
        order(repo, "HOLD", "Mantener posición", 100, 1, 0, 0, true, true);

        OrderType recon = order(repo, "RECON", "Reconocimiento", 100, 2, RECON_COOLDOWN_TURNS, 1, true, false);
        recon.getAllowedClasses().add(byCode.get("LIGHT_FIGHTER"));
        repo.save(recon);
        modifier(modRepo, recon, byCode.get("LIGHT_FIGHTER"), ModifierStat.SIGNATURE, ModifierOperation.MULTIPLY, 0.5);

        order(repo, "FALL_BACK", "Repliegue", 100, 1, 0, -1, false, false);   // la Retirada se crea en ensureStructuralOrders
    }

    private OrderType order(OrderTypeRepository repo, String code, String name, int commitment, int duration,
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

    private OrderTypeModifier modifier(OrderTypeModifierRepository repo, OrderType order, ShipClass shipClass,
                                       ModifierStat stat, ModifierOperation op, double amount) {
        OrderTypeModifier m = new OrderTypeModifier();
        m.setOrderType(order);
        m.setShipClass(shipClass);
        m.setStat(stat);
        m.setOperation(op);
        m.setAmount(amount);
        return repo.save(m);
    }
}
