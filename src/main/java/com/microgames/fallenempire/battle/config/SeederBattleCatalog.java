package com.microgames.fallenempire.battle.config;

import java.util.List;
import java.util.Map;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.context.annotation.Configuration;

import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.ModifierOperation;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.MovementMode;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.OrderTypeModifier;
import com.microgames.fallenempire.battle.entities.SensorType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.StrategyType;
import com.microgames.fallenempire.battle.entities.StrategyTypeModifier;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.entities.WeaponRange;
import com.microgames.fallenempire.battle.repository.BattleZoneRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeModifierRepository;
import com.microgames.fallenempire.battle.repository.StrategyTypeModifierRepository;
import com.microgames.fallenempire.battle.repository.StrategyTypeRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRangeRepository;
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

    /** Valores iniciales de Avance (provisionales). */
    private static final double ADVANCE_ACCURACY_MULTIPLIER = 0.9;
    private static final double ADVANCE_EXPOSURE_MULTIPLIER = 1.15;

    /**
     * Reconocimiento (provisional): en destino sube el tope a 100 y suma cada turno. Con 2 turnos lo de su zona pasa
     * del suelo a 100 y lo de la zona siguiente a ~85.
     */
    private static final double RECON_ZONE_INFO = 60.0;
    private static final double RECON_NEXT_ZONE_INFO = 40.0;
    // Valores anteriores, para subirlos una sola vez en las BD ya sembradas (ensureReconAndFighterBoost).
    private static final double OLD_RECON_ZONE_INFO = 40.0;
    private static final double OLD_RECON_NEXT_ZONE_INFO = 25.0;
    private static final Map<String, int[]> FIGHTER_EVASION = Map.of(   // clase -> { antes, ahora }
            "LIGHT_FIGHTER", new int[] { 40, 60 },
            "HEAVY_FIGHTER", new int[] { 30, 45 });

    /** Sensores de cada clase: tipo y potencia (provisional). */
    private static final Map<String, SensorType> SENSOR_TYPES = Map.of(
            "LIGHT_FIGHTER", SensorType.PROXIMITY,
            "HEAVY_FIGHTER", SensorType.PROXIMITY,
            "DESTROYER", SensorType.LONG_RANGE,
            "CRUISER", SensorType.LONG_RANGE,
            "BATTLESHIP", SensorType.LONG_RANGE,
            "CAPITAL", SensorType.COMMAND_NETWORK);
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
     * Perfil de disparo de cada arma (provisional): resolución, velocidad de seguimiento y umbral de fijación.
     * Las ligeras: resolución baja (aciertan a blancos pequeños), seguimiento alto y fijan pronto. Las pesadas:
     * resolución alta, seguimiento bajo y fijación lenta.
     */
    private static final Map<String, double[]> WEAPON_PROFILES = Map.ofEntries(
            Map.entry("AUTOCANNON",        new double[] { 10, 60, 0.3 }),
            Map.entry("LIGHT_MISSILE",     new double[] { 15, 40, 0.6 }),
            Map.entry("ASSAULT_CANNON",    new double[] { 15, 45, 0.4 }),
            Map.entry("TORPEDO",     new double[] { 40, 25, 0.8 }),
            Map.entry("ANTI_AIR",          new double[] { 8, 80, 0.3 }),
            Map.entry("HEAVY_CANNON",  new double[] { 30, 15, 0.8 }),
            Map.entry("ARTILLERY",         new double[] { 60, 6, 1.0 }),
            Map.entry("MEDIUM_CANNON",     new double[] { 30, 20, 0.7 }),
            Map.entry("MAIN_BATTERY", new double[] { 80, 5, 1.0 }),
            Map.entry("SECONDARY_BATTERY", new double[] { 20, 30, 0.5 }),
            Map.entry("HEAVY_BATTERY",    new double[] { 60, 8, 1.0 }));

    /**
     * Tabla de alcances (provisional): eficacia a distancia efectiva 0, 1, 2, 3 y 4. Más allá del último valor, fuera
     * de alcance. El arma 1 de cada clase es la de corta distancia y el arma 2 la de distancia.
     */
    private static final Map<String, double[]> WEAPON_RANGES = Map.ofEntries(
            Map.entry("AUTOCANNON",        new double[] { 1.0, 0.25 }),
            Map.entry("LIGHT_MISSILE",     new double[] { 0.4, 1.0, 0.7 }),
            Map.entry("ASSAULT_CANNON",    new double[] { 1.0, 0.35 }),
            Map.entry("TORPEDO",     new double[] { 0.35, 1.0 }),
            Map.entry("ANTI_AIR",          new double[] { 1.0, 0.5 }),
            Map.entry("HEAVY_CANNON",  new double[] { 0.6, 1.0, 0.45 }),
            Map.entry("MEDIUM_CANNON",     new double[] { 1.0, 0.8, 0.4 }),
            Map.entry("SECONDARY_BATTERY", new double[] { 1.0, 0.7, 0.3 }),
            Map.entry("ARTILLERY",         new double[] { 0.2, 0.5, 0.9, 1.0, 0.7 }),
            Map.entry("MAIN_BATTERY", new double[] { 0.2, 0.4, 0.8, 1.0, 0.8 }),
            Map.entry("HEAVY_BATTERY",    new double[] { 0.3, 0.6, 1.0, 1.0, 0.7 }));

    /** Prioridad de objetivo de cada arma: el tamaño de blanco que prefiere. */
    private static final Map<String, ShipSize> WEAPON_PREFERRED_SIZES = Map.ofEntries(
            Map.entry("AUTOCANNON", ShipSize.SMALL),
            Map.entry("LIGHT_MISSILE", ShipSize.MEDIUM),
            Map.entry("ASSAULT_CANNON", ShipSize.SMALL),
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
                                        WeaponRangeRepository weaponRanges,
                                        StrategyTypeRepository strategyTypes,
                                        StrategyTypeModifierRepository strategyModifiers) {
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
            ensureWeaponRanges(weapons, weaponRanges);
            ensureLoadoutSlots(classes, weapons, loadouts);
            ensurePlayerOrders(orders);
            ensureMissileDefense(classes);
            ensureInformationModel(classes, weapons, weaponRanges, orders);
            ensureReconChoice(orders);
            ensureWeaponNamesAndCooldowns(weapons);
            ensureRevaluation(classes, weapons, weaponRanges);
            ensureBombardOrder(orders, orderModifiers, classes);
            ensureWeaponReveal(weapons);
            ensureReconAndFighterBoost(orders, classes);
            ensureShieldNerf(classes);
            ensureTacticalOrders(orders, orderModifiers, classes);
            ensureBaseStrategy(strategyTypes, strategyModifiers);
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
        };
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
     * por el camino, y al llegar, solo ese turno, su cañón de asalto acierta mucho más a 1 zona, a cambio de evasión y
     * delación. Después vuelve a su zona de origen. El enfriamiento empieza al volver.
     */
    private static final double SUPPORT_FIRE_NEIGHBOR_RANGE = 2.0;
    private static final double SUPPORT_FIRE_EVASION = 0.8;
    private static final double SUPPORT_FIRE_REVEAL = 1.5;

    private void ensureSupportFire(OrderTypeRepository repo, OrderTypeModifierRepository modRepo,
                                   ShipClassRepository classes) {
        tacticalOrder(repo, modRepo, classes, "SUPPORT_FIRE", "Fuego de apoyo", OrderBehavior.STANDARD,
                "HEAVY_FIGHTER", 1, 2, 0, false, new Object[][] {
                        { ModifierStat.NEIGHBOR_RANGE, SUPPORT_FIRE_NEIGHBOR_RANGE },
                        { ModifierStat.EVASION, SUPPORT_FIRE_EVASION },
                        { ModifierStat.CANNON_REVEAL, SUPPORT_FIRE_REVEAL } });
        // Misión de ataque: zona objetivo a elegir entre la suya (0) y la siguiente (1), bonificaciones solo en destino y
        // vuelta al origen.
        repo.findByCode("SUPPORT_FIRE").filter(o -> !o.isModifiersOnStation() || !o.isAutoReturn()).ifPresent(o -> {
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

    // ---------- Órdenes del destructor ----------

    /** Defensa rápida: blancos más cercanos, fija algo antes e intercepta algo más, a cambio de sensores. */
    private static final double QUICK_DEFENSE_NEAREST = 2.0;   // > 1: activo
    private static final double QUICK_DEFENSE_ACQUISITION = 1.25;
    private static final double QUICK_DEFENSE_INTERCEPTION = 1.2;
    private static final double QUICK_DEFENSE_SENSORS = 0.75;
    /** Escaneo de alta potencia: sensores ×1,5 en su zona, ×1,25 a 1 zona y ×1,1 a 2; firma ×1,15. */
    private static final double SCAN_SAME_ZONE = 1.5;
    private static final double SCAN_NEXT_ZONE = 1.25;
    private static final double SCAN_FAR_ZONE = 1.1;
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
                        { ModifierStat.SENSORS_SAME_ZONE, SCAN_SAME_ZONE },
                        { ModifierStat.SENSORS_NEXT_ZONE, SCAN_NEXT_ZONE },
                        { ModifierStat.SENSORS_FAR_ZONE, SCAN_FAR_ZONE },
                        { ModifierStat.SIGNATURE, SCAN_SIGNATURE } });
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
            w.setAccuracy(0);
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
        // código, nombre, casco, escudo, regen, blindaje, evasión, firma, velocidad, sensores, adquisición
        ship(classes, "SUPPORT_SHIP", "Nave de apoyo", 1560, 900, 140, 20, 8, 18, 50, 60, 0.3);
        ShipClass c = classes.findByCode("SUPPORT_SHIP").orElseThrow();
        c.setSize(ShipSize.MEDIUM);
        c.setSensorType(SensorType.LONG_RANGE);
        c.setMissileDefense(0.15);
        c.setShieldHardness(65);
        classes.save(c);
        loadout(loadouts, classes, weapons, "SUPPORT_SHIP", "ANTI_AIR", 2, "SERVICE_BAY", 4);
    }

    /** Transferir energía pasa de la capital a la nave de apoyo. */
    private void ensureEnergyTransferOnSupportShip(OrderTypeRepository orders, ShipClassRepository classes) {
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
                                        WeaponRangeRepository ranges, OrderTypeRepository orders) {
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
        double[] destroyer = WEAPON_RANGES.get("HEAVY_CANNON");
        Long destroyerCannonId = weapons.findAll().stream().filter(w -> "HEAVY_CANNON".equals(w.getCode()))
                .map(Weapon::getId).findFirst().orElse(null);
        for (WeaponRange r : ranges.findAll()) {
            // el id del arma se lee sin cargarla (la relación es lazy y aquí no hay transacción)
            if (destroyerCannonId == null || !destroyerCannonId.equals(r.getWeapon().getId())) {
                continue;
            }
            if (r.getDistance() >= destroyer.length) {
                ranges.delete(r);
            } else {
                r.setEfficiency(destroyer[r.getDistance()]);
                ranges.save(r);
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

    /** Revalorización de las armas: daño por impacto (números de Fibonacci) y penetración. */
    private static final Map<String, int[]> WEAPON_DAMAGE = Map.ofEntries(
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
     * Aplica CLASS_DEFENSE y WEAPON_DAMAGE. Se aplica una vez: mientras alguna clase no tenga dureza de escudo (la
     * columna nueva nace a 0), así no pisa ajustes posteriores hechos en la BD.
     */
    private void ensureRevaluation(ShipClassRepository classes, WeaponRepository weapons,
                                   WeaponRangeRepository ranges) {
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
        // Alcances recortados en WEAPON_RANGES (el torpedo, a 0-1 zonas): se borran las filas que sobran. El arma de
        // la fila es perezosa y aquí no hay transacción: se compara por id (el id del proxy no lo inicializa).
        Map<Long, String> codeById = new java.util.HashMap<>();
        weapons.findAll().forEach(w -> codeById.put(w.getId(), w.getCode()));
        for (WeaponRange r : ranges.findAll()) {
            double[] row = WEAPON_RANGES.get(codeById.get(r.getWeapon().getId()));
            if (row != null && r.getDistance() >= row.length) {
                ranges.delete(r);
            }
        }
        weapons.findByCode("TORPEDO").ifPresent(w -> {
            w.setRangeZones(WEAPON_RANGES.get("TORPEDO").length - 1);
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
            Map.entry("ARTILLERY",         new Object[] { "Artillería", 3 }),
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

    /** Tabla de alcances. Solo si está vacía, así no pisa ajustes posteriores hechos en la BD. */
    private void ensureWeaponRanges(WeaponRepository weapons, WeaponRangeRepository repo) {
        if (repo.count() > 0) {
            return;
        }
        for (Weapon w : weapons.findAll()) {
            double[] row = WEAPON_RANGES.get(w.getCode());
            if (row == null) {
                continue;
            }
            for (int d = 0; d < row.length; d++) {
                WeaponRange r = new WeaponRange();
                r.setWeapon(w);
                r.setDistance(d);
                r.setEfficiency(row[d]);
                repo.save(r);
            }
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
        w.setTrackingSpeed(p[1]);
        w.setLockThreshold(p[2]);
        w.setPreferredSize(WEAPON_PREFERRED_SIZES.get(w.getCode()));
        double[] range = WEAPON_RANGES.get(w.getCode());
        if (range != null) {
            w.setRangeZones(range.length - 1);   // alcance máximo = última distancia de la tabla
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
            if (o.getReconZoneInfo() == OLD_RECON_ZONE_INFO && o.getReconNextZoneInfo() == OLD_RECON_NEXT_ZONE_INFO) {
                o.setReconZoneInfo(RECON_ZONE_INFO);
                o.setReconNextZoneInfo(RECON_NEXT_ZONE_INFO);
                orderRepo.save(o);
            }
        });
        FIGHTER_EVASION.forEach((code, v) -> classRepo.findByCode(code).ifPresent(c -> {
            if (c.getEvasion() == v[0]) {
                c.setEvasion(v[1]);
                classRepo.save(c);
            }
        }));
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
    private void ensureCapitalOrders(OrderTypeRepository repo, OrderTypeModifierRepository modRepo) {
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
        tacticalOrder(repo, modRepo, classes, "BARRAGE", "Artillería", OrderBehavior.BARRAGE, "CRUISER",
                1, 3, 0, false, new Object[][] { { ModifierStat.REVEAL, 0.75 } });
        tacticalOrder(repo, modRepo, classes, "DRAW_FIRE", "Atraer el fuego", OrderBehavior.EFFECT, "BATTLESHIP",
                2, 4, 0, false, new Object[][] { { ModifierStat.REVEAL, 2.0 }, { ModifierStat.SHIELD_REGEN, 1.25 } });
        tacticalOrder(repo, modRepo, classes, "ATTACK_ORDER", "Orden de ataque", OrderBehavior.EFFECT, "CAPITAL",
                CAPITAL_ORDER_TURNS, 12, 2, true, new Object[][] { { ModifierStat.ACCURACY, CAPITAL_ORDER_BONUS } });
        tacticalOrder(repo, modRepo, classes, "EVASION_ORDER", "Orden de evasión", OrderBehavior.EFFECT, "CAPITAL",
                CAPITAL_ORDER_TURNS, 12, 2, true, new Object[][] { { ModifierStat.EVASION, CAPITAL_ORDER_BONUS } });
        ensureCapitalOrders(repo, modRepo);
        tacticalOrder(repo, modRepo, classes, "ENERGY_TRANSFER", "Transferir energía", OrderBehavior.ENERGY_TRANSFER,
                "CAPITAL", 1, 0, 1, false, new Object[0][]);
        // Superioridad aérea: ve antes a los enemigos de su zona y los fija más rápido, pero solo dispara allí.
        tacticalOrder(repo, modRepo, classes, "AIR_SUPERIORITY", "Superioridad aérea", OrderBehavior.EFFECT,
                "LIGHT_FIGHTER", 1, 2, 0, false, new Object[][] { { ModifierStat.CLOSE_DETECTION, 2.0 },
                        { ModifierStat.REACH, 0.0 }, { ModifierStat.ACQUISITION, 1.5 } });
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

    /** Toma de posiciones: un poco más de evasión y de exposición. */
    private static final double TAKE_POSITIONS_EVASION = 1.10;
    private static final double TAKE_POSITIONS_EXPOSURE = 1.10;

    /**
     * Estrategia base (la de por defecto, gratis): Toma de posiciones. Se crea una vez.
     */
    private void ensureBaseStrategy(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo) {
        if (repo.existsByCode("TAKE_POSITIONS")) {
            return;
        }
        StrategyType t = new StrategyType();
        t.setCode("TAKE_POSITIONS");
        t.setName("Toma de posiciones");
        t.setDescription("Todos los grupos esquivan un poco más (evasión ×1,1), pero se exponen un poco más (×1,1).");
        t.setCommandCost(0);
        t.setDurationTurns(4);
        t.setDefaultStrategy(true);
        StrategyType saved = repo.save(t);
        strategyModifier(modRepo, saved, ModifierStat.EVASION, TAKE_POSITIONS_EVASION);
        strategyModifier(modRepo, saved, ModifierStat.EXPOSURE, TAKE_POSITIONS_EXPOSURE);
    }

    /** Resto de estrategias (gratis, como todas). Se crean una vez cada una. */
    private void ensureStrategies(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo) {
        strategy(repo, modRepo, "TARGET_ELIMINATION", "Eliminación de objetivos",
                "Precisión ×1,15 y velocidad ×1,2, a cambio de algo menos de evasión (×0,9).", 0,
                new Object[][] { { ModifierStat.ACCURACY, 1.15 }, { ModifierStat.SPEED, 1.2 },
                        { ModifierStat.EVASION, 0.9 } });
        strategy(repo, modRepo, "EVASIVE_MANEUVERS", "Maniobras evasivas",
                "Evasión ×1,2 y el enemigo pierde un 50 % más rápido la información que tiene de tus grupos.", 0,
                new Object[][] { { ModifierStat.EVASION, 1.2 }, { ModifierStat.INFO_LOSS, 1.5 } });
        strategy(repo, modRepo, "AIM_AND_FIRE", "Apuntar y disparar",
                "Adquisición de objetivos ×1,25 y seguimiento de las armas ×1,25, a cambio de algo menos de evasión (×0,9).",
                0, new Object[][] { { ModifierStat.ACQUISITION, 1.25 }, { ModifierStat.TRACKING, 1.25 },
                        { ModifierStat.EVASION, 0.9 } });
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
     * sin cooldown, sin estancia (queda libre al llegar). Velocidad normal; durante el avance el grupo sigue
     * combatiendo con precisión reducida y es adquirido por el enemigo algo más rápido (EXPOSURE).
     */
    private void ensureAdvanceOrder(OrderTypeRepository repo, OrderTypeModifierRepository modRepo) {
        if (repo.existsByCode("ADVANCE")) {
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
        o = repo.save(o);
        // shipClass null = afecta a todas las clases del grupo
        modifier(modRepo, o, null, ModifierStat.ACCURACY, ModifierOperation.MULTIPLY, ADVANCE_ACCURACY_MULTIPLIER);
        modifier(modRepo, o, null, ModifierStat.EXPOSURE, ModifierOperation.MULTIPLY, ADVANCE_EXPOSURE_MULTIPLIER);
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
        weapon(repo, "AUTOCANNON", "Autocañón", 21, 4, 0.9, 0, 0, false, 2, 0);
        weapon(repo, "LIGHT_MISSILE", "Misil ligero", 89, 30, 0.8, 1, 2, true, 2, 0);
        weapon(repo, "ASSAULT_CANNON", "Cañón de asalto", 34, 10, 0.85, 1, 0, false, 2, 0);
        weapon(repo, "TORPEDO", "Torpedo", 377, 90, 0.8, 1, 3, true, 2, 0);
        weapon(repo, "ANTI_AIR", "Antiaéreo", 21, 5, 0.9, 0, 0, false, 2, 1);
        weapon(repo, "HEAVY_CANNON", "Cañón pesado", 144, 40, 0.8, 2, 1, false, 2, 0);
        weapon(repo, "ARTILLERY", "Artillería", 233, 70, 0.75, 4, 3, false, 1, 0);
        weapon(repo, "MEDIUM_CANNON", "Cañón medio", 55, 25, 0.85, 1, 1, false, 2, 0);
        weapon(repo, "MAIN_BATTERY", "Batería principal", 610, 120, 0.7, 4, 3, false, 1, 0);
        weapon(repo, "SECONDARY_BATTERY", "Batería secundaria", 55, 25, 0.85, 1, 1, false, 2, 0);
        weapon(repo, "HEAVY_BATTERY", "Batería pesada", 233, 70, 0.75, 4, 1, false, 1, 0);
    }

    private void weapon(WeaponRepository repo, String code, String name, double damage, double penetration,
                        double accuracy, int range, int cooldown, boolean interceptable,
                        int minVisibility, int interceptCapacity) {
        Weapon w = new Weapon();
        w.setCode(code);
        w.setName(name);
        w.setDamage(damage);
        w.setPenetration(penetration);
        w.setAccuracy(accuracy);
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
        ship(repo, "LIGHT_FIGHTER", "Caza ligero", 120, 60, 15, 5, 60, 10, 150, 20, 0.6);
        ship(repo, "HEAVY_FIGHTER", "Caza pesado", 240, 120, 24, 10, 45, 15, 120, 20, 0.5);
        ship(repo, "DESTROYER", "Destructor", 960, 600, 120, 30, 20, 30, 80, 40, 0.5);
        ship(repo, "CRUISER", "Crucero", 1560, 1000, 150, 50, 10, 50, 60, 50, 0.4);
        ship(repo, "BATTLESHIP", "Acorazado", 4080, 1800, 180, 90, 5, 100, 40, 40, 0.25);
        ship(repo, "CAPITAL", "Capital", 2520, 3600, 720, 60, 8, 80, 50, 80, 0.4);
    }

    private void ship(ShipClassRepository repo, String code, String name, int hull, int shield, int shieldRegen,
                      int armor, int evasion, int signature, int speed, int sensors, double acquisition) {
        ShipClass s = new ShipClass();
        s.setCode(code);
        s.setName(name);
        s.setHull(hull);
        s.setShield(shield);
        s.setShieldRegen(shieldRegen);
        s.setArmor(armor);
        s.setEvasion(evasion);
        s.setSignature(signature);
        s.setSpeed(speed);
        s.setSensors(sensors);
        s.setAcquisition(acquisition);
        if ("CAPITAL".equals(code)) {
            s.setCommandRadius(2);
        }
        repo.save(s);
    }

    // ---------- Armas por clase ----------

    private void seedLoadouts(ShipClassWeaponRepository repo, ShipClassRepository classes, WeaponRepository weapons) {
        loadout(repo, classes, weapons, "LIGHT_FIGHTER", "AUTOCANNON", 4, "LIGHT_MISSILE", 2);
        loadout(repo, classes, weapons, "HEAVY_FIGHTER", "ASSAULT_CANNON", 4, "TORPEDO", 1);
        loadout(repo, classes, weapons, "DESTROYER", "ANTI_AIR", 6, "HEAVY_CANNON", 2);
        loadout(repo, classes, weapons, "CRUISER", "MEDIUM_CANNON", 6, "ARTILLERY", 4);
        loadout(repo, classes, weapons, "BATTLESHIP", "SECONDARY_BATTERY", 10, "MAIN_BATTERY", 4);
        loadout(repo, classes, weapons, "CAPITAL", "MEDIUM_CANNON", 6, "HEAVY_BATTERY", 3);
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
