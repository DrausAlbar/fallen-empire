package com.microgames.fallenempire.battle.config;

import java.util.List;
import java.util.Map;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.context.annotation.Configuration;

import com.microgames.fallenempire.battle.combat.CombatEngine;
import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.combat.TrackingFormulas;
import com.microgames.fallenempire.battle.entities.BattleSettings;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.ModifierOperation;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.MovementMode;
import com.microgames.fallenempire.battle.entities.OrderCategory;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.OrderTypeModifier;
import com.microgames.fallenempire.battle.entities.ShipClassEquipment;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.StrategyType;
import com.microgames.fallenempire.battle.entities.ServicePriority;
import com.microgames.fallenempire.battle.entities.Tactic;
import com.microgames.fallenempire.battle.entities.StrategyTypeModifier;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.BattleSettingsRepository;
import com.microgames.fallenempire.battle.repository.BattleZoneRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeModifierRepository;
import com.microgames.fallenempire.battle.repository.StrategyTypeModifierRepository;
import com.microgames.fallenempire.battle.repository.StrategyTypeRepository;
import com.microgames.fallenempire.battle.repository.TacticRepository;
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
 * Las estrategias quedan sin efectos a propósito.
 *
 * Las órdenes que se añaden después de la primera carga (REINFORCE, ADVANCE) se crean con un bloque "asegurar":
 * solo se insertan si no existen, así aparecen también en una BD ya poblada.
 */
@Configuration
public class SeederBattleCatalog {

    /** Órdenes que aparecen en el menú del jugador (el resto, sin terminar, quedan ocultas). */
    private static final List<String> PLAYER_ORDER_CODES = List.of("HOLD", "ADVANCE", "RECON", "FALL_BACK", "REINFORCE");


    /** El reconocimiento va de 1 a RECON_MAX_ZONE_OFFSET zonas adelante (elige el jugador). */
    private static final int RECON_MAX_ZONE_OFFSET = 2;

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
                                        BattleSettingsRepository battleSettings,
                                        TacticRepository tactics) {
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
            ensureReconCovert(orders);
            ensureWeaponProfiles(weapons);
            ensureLoadoutSlots(classes, weapons, loadouts);
            ensurePlayerOrders(orders);
            ensureReconChoice(orders);
            ensureWeaponNamesAndCooldowns(weapons);
            ensureRevaluation(classes, weapons);
            ensureBombardOrder(orders, orderModifiers, classes);
            ensureWeaponReveal(weapons);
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
            ensureStrategiesWithoutEffects(strategyTypes, strategyModifiers);
            ensureMovementOrders(orders, orderModifiers);
            ensureStandardTactics(tactics, classes);
            ensurePatrolMission(orders);
            ensureOrderCategories(orders);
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
            ensureBigShipsLife(classes);
            ensureLightFighterValue(classes);
            ensureSmallShipManeuverability(classes);
            ensureShipValues(classes);
            ensureWeaponDamageRebalance(weapons);
            ensureLoadoutRebalance(classes, weapons, loadouts);
            ensureLifeForNewDamage(classes);
            ensurePropulsion(classes, equipment, classEquipment);
            ensureAfterburners(equipment);
            ensureEmergencyManeuvers(equipment);
            ensureBombardSensors(orders, orderModifiers);
            ensureMobileArtillery(orders, orderModifiers);
            ensureSupportFireRework(orders, orderModifiers);
            ensureQuickDefenseRework(orders, orderModifiers);
            ensureBattleSettings(battleSettings);
            ensureAmmoCosts(weapons);
            ensureGenericFireControl(classes, equipment, classEquipment);
            ensureGenericSensors(classes, equipment, classEquipment);
            ensureIntelSensors(equipment);
            ensureSensorPower(equipment);
            ensureReconIntel(orders, orderModifiers);
            ensureGroupFireControl(classes, equipment, classEquipment);
            ensureFireControlProfiles(classes, equipment, classEquipment);
            ensureWeaponLocks(weapons);
            ensureServiceBays(weapons, classes, loadouts);
            ensureResupplyMission(orders);
            ensureServiceTactics(tactics, classes);
            ensureMissileSpeeds(weapons);
            ensureAmmoReserves(weapons);
            ensureDodgeProfiles(weapons);
            ensureTargetPriorities(classes);
            ensureRevealPerShot(weapons);
            ensureImpactRebalance(classes, weapons);
            SignatureScale.apply(classes, weapons, loadouts, equipment);   // ensureSignatureScale
            ensureThirdSlot(classes, weapons, loadouts);
            ensureFlightMissileSpeeds(weapons);
            ensureRemovedWeapons(weapons, loadouts);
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
     * Rol de cada clase y su reparto (ataque, resistencia y utilidad), solo en las clases sin rol todavía. El valor lo
     * calcula ShipValue (firma, velocidad y maniobrabilidad) al sincronizar los componentes.
     */
    private void ensureShipValues(ShipClassRepository classes) {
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

    /** Propulsores que permiten las maniobras de emergencia: los ligeros y los medios (el pesado, no). */
    private static final Map<String, Boolean> EMERGENCY_MANEUVERS = Map.of(
            "THRUSTER_LIGHT", true, "THRUSTER_MEDIUM", true, "THRUSTER_HEAVY", false);

    /** Fija las maniobras de emergencia en los propulsores estándar que aún no las tienen fijadas (null). */
    private void ensureEmergencyManeuvers(EquipmentRepository equipment) {
        EMERGENCY_MANEUVERS.forEach((code, allowed) -> equipment.findByCode(code)
                .filter(e -> e.getEmergencyManeuversSetting() == null)
                .ifPresent(e -> {
                    e.setEmergencyManeuvers(allowed);
                    equipment.save(e);
                }));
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
            double[] before = componentValues(c);
            ShipComponents.apply(c, mounts);
            if (!java.util.Arrays.equals(before, componentValues(c))) {
                classes.save(c);
            }
        }
    }

    /** Los valores de la clase que fija ShipComponents.apply: si cambia alguno, se guarda. */
    private static double[] componentValues(ShipClass c) {
        return new double[] { c.getSpeed(), c.getAfterburnerSpeed(), c.getAfterburnerSignature(), c.getFuelTankCost(),
                c.isEmergencyManeuvers() ? 1 : 0, c.getSensorFocus(), c.getSensorAmplitude(), c.getSensorFrequency(),
                c.getSensorEmission(), c.getSensorPower(), c.getTrackChannels(), c.getTrackAcquisition(), c.getTrackRetention(),
                c.getTrackOpportunityBonus(), c.getValue() };
    }

    /**
     * Los 4 sensores genéricos (PROVISIONAL, falta calibrar): código, nombre, foco (distancia del eje), amplitud
     * modulada (firma de grupo), frecuencia de onda (% del camino al objetivo por tick), emisión (% de firma),
     * descripción y potencia (100 = referencia; IntelFormulas.powerFactor). Referencias de distancia: misma zona 0, de frente a frente 800, de línea a línea 1400, de
     * retaguardia a retaguardia 2100.
     */
    private static final List<Object[]> GENERIC_SENSORS = List.of(
            new Object[] { "SENSOR_RECON", "Sensores de reconocimiento", 1200.0, 120.0, 6.0, 15.0,
                    "Para explorar: enfocados lejos y afinados para naves pequeñas; rápidos, pero se dejan ver." , 120.0 },
            new Object[] { "SENSOR_SURVEILLANCE", "Sensores de vigilancia", 300.0, 600.0, 5.0, 10.0,
                    "Vigilan su entorno: enfocados cerca y afinados para cazas y escoltas." , 90.0 },
            new Object[] { "SENSOR_COMBAT", "Sensores de combate", 900.0, 4800.0, 3.0, 10.0,
                    "De línea: enfocados a media distancia y afinados para naves medianas y grandes; lentos." , 100.0 },
            new Object[] { "SENSOR_BOMBARD", "Sensores de bombardeo", 300.0, 4800.0, 5.0, 5.0,
                    "Para atacar naves grandes de cerca: enfocados cerca, afinados para naves grandes y discretos." , 80.0 });

    /**
     * Valores de inteligencia de los sensores genéricos (foco, amplitud, frecuencia y emisión): solo en los que aún no
     * tienen ninguno (recién pasados del modelo de potencia, frecuencia y onda), así no pisa lo editado en la
     * herramienta.
     */
    private void ensureIntelSensors(EquipmentRepository equipment) {
        for (Object[] g : GENERIC_SENSORS) {
            equipment.findByCode((String) g[0]).ifPresent(e -> {
                if (e.getSensorFocus() != 0 || e.getSensorAmplitude() != 0 || e.getSensorFrequency() != 0
                        || e.getSensorEmission() != 0) {
                    return;
                }
                setSensorValues(e, g);
                equipment.save(e);
            });
        }
    }

    private static void setSensorValues(Equipment e, Object[] g) {
        e.setSensorFocus((Double) g[2]);
        e.setSensorAmplitude((Double) g[3]);
        e.setSensorFrequency((Double) g[4]);
        e.setSensorEmission((Double) g[5]);
        e.setDescription((String) g[6]);
        e.setSensorPower((Double) g[7]);
    }

    /**
     * Potencia de los sensores genéricos: solo en los que aún no tienen (0, columna recién creada), así no pisa lo
     * editado en la herramienta.
     */
    private void ensureSensorPower(EquipmentRepository equipment) {
        for (Object[] g : GENERIC_SENSORS) {
            equipment.findByCode((String) g[0]).ifPresent(e -> {
                if (e.getSensorPower() != 0) {
                    return;
                }
                e.setSensorPower((Double) g[7]);
                equipment.save(e);
            });
        }
    }

    /** Puntos de objetivo de inteligencia que suma el reconocimiento en destino (sustituye a su ganancia fija). */
    private static final double RECON_INTEL_TARGET = 20.0;

    /** El reconocimiento suma INTEL_TARGET en destino (si aún no lo tiene). */
    private void ensureReconIntel(OrderTypeRepository repo, OrderTypeModifierRepository modRepo) {
        repo.findByCode("RECON").ifPresent(recon -> {
            if (modRepo.findByOrderTypeId(recon.getId()).stream().anyMatch(m -> m.getStat() == ModifierStat.INTEL_TARGET)) {
                return;
            }
            OrderTypeModifier m = modifier(modRepo, recon, null, ModifierStat.INTEL_TARGET, ModifierOperation.ADD,
                    RECON_INTEL_TARGET);
            m.setOnStation(true);
            modRepo.save(m);
        });
    }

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
                setSensorValues(n, g);
                equipment.save(n);
            }
        }
        mountMissingSensors(classes, equipment, classEquipment);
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

    /** Monta el sensor genérico de su clase en las clases que no llevan ninguno (base de datos nueva). */
    private void mountMissingSensors(ShipClassRepository classes, EquipmentRepository equipment,
                                     ShipClassEquipmentRepository classEquipment) {
        Map<Long, EquipmentType> typeById = new java.util.HashMap<>();
        equipment.findAll().forEach(e -> typeById.put(e.getId(), e.getType()));
        for (ShipClass c : classes.findAll()) {
            // por id: la pieza montada es perezosa y aquí no hay sesión abierta
            boolean mounted = classEquipment.findByShipClassId(c.getId()).stream()
                    .anyMatch(m -> typeById.get(m.getEquipment().getId()) == EquipmentType.SENSOR);
            if (mounted) {
                continue;
            }
            equipment.findByCode(genericSensor(c.getCode())).ifPresent(e -> {
                ShipClassEquipment m = new ShipClassEquipment();
                m.setShipClass(c);
                m.setEquipment(e);
                classEquipment.save(m);
            });
        }
    }

    private static final int DEFAULT_CHANNELS = 3;

    /** Las 5 computadoras de tiro genéricas: código, nombre y adquisición (todas con 3 canales). */
    private static final List<Object[]> GENERIC_FIRE_CONTROLS = List.of(
            new Object[] { "FIRE_CONTROL_FIGHTER",   "Computadora de tiro de caza",    0.6 },
            new Object[] { "FIRE_CONTROL_ESCORT",    "Computadora de tiro de escolta", 0.5 },
            new Object[] { "FIRE_CONTROL_LINE",      "Computadora de tiro de línea",   0.4 },
            new Object[] { "FIRE_CONTROL_AUXILIARY", "Computadora de tiro auxiliar",   0.3 },
            new Object[] { "FIRE_CONTROL_HEAVY",     "Computadora de tiro pesada",     0.25 });

    /** Computadoras de tiro actuales que no son de las cinco genéricas (las crea ensureFireControlProfiles): no se borran. */
    private static final java.util.Set<String> CURRENT_FIRE_CONTROLS = java.util.Set.of("FIRE_CONTROL_COMMAND");

    /** Genérica de cada clase (la de su antigua adquisición); las clases nuevas llevan la de línea. */
    private static String genericFireControl(String classCode) {
        return switch (classCode) {
            case "LIGHT_FIGHTER" -> "FIRE_CONTROL_FIGHTER";
            case "HEAVY_FIGHTER", "DESTROYER" -> "FIRE_CONTROL_ESCORT";
            case "SUPPORT_SHIP" -> "FIRE_CONTROL_AUXILIARY";
            case "BATTLESHIP" -> "FIRE_CONTROL_HEAVY";
            case "CAPITAL" -> "FIRE_CONTROL_COMMAND";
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
                n.setDescription("Sigue hasta " + DEFAULT_CHANNELS + " pistas a la vez (principal, prioritaria y "
                        + "oportunidad) y gana rastreo sobre ellas cada tick.");
                equipment.save(n);
            }
        }
        List<Equipment> old = equipment.findAll().stream()
                .filter(e -> e.getType() == EquipmentType.FIRE_CONTROL && !generic.contains(e.getCode())
                        && !CURRENT_FIRE_CONTROLS.contains(e.getCode()) && e.getCode().startsWith("FIRE_CONTROL_"))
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
     * Una computadora de tiro por grupo (antes, una por arma): deja en cada clase una sola, sin ranura (la que tenía la
     * ranura 1 o, si no, la primera) y borra las demás; a la que no tiene ninguna le monta la genérica de su clase.
     */
    private void ensureGroupFireControl(ShipClassRepository classes, EquipmentRepository equipment,
                                        ShipClassEquipmentRepository classEquipment) {
        Map<Long, EquipmentType> typeById = new java.util.HashMap<>();
        equipment.findAll().forEach(e -> typeById.put(e.getId(), e.getType()));
        for (ShipClass c : classes.findAll()) {
            // por id: la pieza montada es perezosa y aquí no hay sesión abierta
            List<ShipClassEquipment> computers = classEquipment.findByShipClassId(c.getId()).stream()
                    .filter(m -> typeById.get(m.getEquipment().getId()) == EquipmentType.FIRE_CONTROL)
                    .sorted(java.util.Comparator.comparing((ShipClassEquipment m) -> m.getSlot() != null)
                            .thenComparing(m -> m.getSlot() == null ? 0 : m.getSlot()))
                    .toList();
            if (computers.isEmpty()) {
                Equipment e = equipment.findByCode(genericFireControl(c.getCode())).orElse(null);
                if (e != null) {
                    ShipClassEquipment m = new ShipClassEquipment();
                    m.setShipClass(c);
                    m.setEquipment(e);
                    classEquipment.save(m);
                }
                continue;
            }
            ShipClassEquipment kept = computers.get(0);
            if (kept.getSlot() != null) {
                kept.setSlot(null);
                classEquipment.save(kept);
            }
            if (computers.size() > 1) {
                classEquipment.deleteAll(computers.subList(1, computers.size()));
            }
        }
    }

    /**
     * Perfil de cada computadora de tiro (PROVISIONAL): { código, nombre, pistas, adquisición, retención, bonificación
     * de oportunidad, adquisición anterior }. Solo se aplica a las que siguen con los valores anteriores (3 pistas, su
     * adquisición anterior, retención 0,75 y oportunidad 1,5). La de mando es nueva y pasa a la capital al crearla.
     * Retención: barra que conserva por tick una pista perdida (0,6 → se suelta en unos 6 ticks; 0,85 → en unos 18).
     */
    private static final List<Object[]> FIRE_CONTROL_PROFILES = List.of(
            new Object[] { "FIRE_CONTROL_FIGHTER",   "Computadora de tiro de caza",    2, 0.7,  0.6,  2.0,  0.6 },
            new Object[] { "FIRE_CONTROL_ESCORT",    "Computadora de tiro de escolta", 3, 0.5,  0.7,  1.75, 0.5 },
            new Object[] { "FIRE_CONTROL_LINE",      "Computadora de tiro de línea",   2, 0.4,  0.75, 1.5,  0.4 },
            new Object[] { "FIRE_CONTROL_COMMAND",   "Computadora de tiro de mando",   3, 0.45, 0.8,  1.5,  null },
            new Object[] { "FIRE_CONTROL_AUXILIARY", "Computadora de tiro auxiliar",   2, 0.35, 0.7,  1.25, 0.3 },
            new Object[] { "FIRE_CONTROL_HEAVY",     "Computadora de tiro pesada",     2, 0.25, 0.85, 1.25, 0.25 });

    private void ensureFireControlProfiles(ShipClassRepository classes, EquipmentRepository equipment,
                                           ShipClassEquipmentRepository classEquipment) {
        for (Object[] p : FIRE_CONTROL_PROFILES) {
            String code = (String) p[0];
            Equipment e = equipment.findByCode(code).orElse(null);
            boolean created = e == null;
            if (created) {
                e = new Equipment();
                e.setCode(code);
                e.setName((String) p[1]);
                e.setType(EquipmentType.FIRE_CONTROL);
            } else if (p[6] == null || e.getChannels() != DEFAULT_CHANNELS
                    || Math.abs(e.getAcquisition() - (Double) p[6]) > 1e-9
                    || Math.abs(e.getRetention() - TrackingFormulas.DEFAULT_RETENTION) > 1e-9
                    || Math.abs(e.getOpportunityBonus() - TrackingFormulas.DEFAULT_OPPORTUNITY_BONUS) > 1e-9) {
                continue;   // ya ajustada (aquí o en la herramienta)
            }
            int tracks = (Integer) p[2];
            e.setChannels(tracks);
            e.setAcquisition((Double) p[3]);
            e.setRetention((Double) p[4]);
            e.setOpportunityBonus((Double) p[5]);
            e.setDescription("Sigue " + tracks + " pistas a la vez (" + (tracks >= 3
                    ? "principal, prioritaria y oportunidad" : "principal y prioritaria") + ") y gana rastreo sobre "
                    + "ellas cada tick.");
            Equipment saved = equipment.save(e);
            if (created && "FIRE_CONTROL_COMMAND".equals(code)) {
                mountOnClass(classes, equipment, classEquipment, "CAPITAL", "FIRE_CONTROL_LINE", saved);
            }
        }
    }

    /** Cambia la computadora de tiro de una clase si aún lleva la anterior (por id: el montaje es perezoso). */
    private void mountOnClass(ShipClassRepository classes, EquipmentRepository equipment,
                              ShipClassEquipmentRepository classEquipment, String classCode, String previousCode,
                              Equipment piece) {
        Long previousId = equipment.findByCode(previousCode).map(Equipment::getId).orElse(null);
        classes.findByCode(classCode).ifPresent(c -> classEquipment.findByShipClassId(c.getId()).stream()
                .filter(m -> m.getEquipment().getId().equals(previousId))
                .forEach(m -> {
                    m.setEquipment(piece);
                    classEquipment.save(m);
                }));
    }

    // ---------- Servicio: bahías que reparan y reabastecen, misión de reabastecimiento y reservas ----------

    /** Casco y escudo que repara cada bahía por nave (antes 500) y presupuesto de reabastecimiento (suministros). */
    private static final double BAY_REPAIR = 150;
    private static final double BAY_REPAIR_BEFORE = 500;
    private static final double BAY_RESUPPLY_BUDGET = 100;
    /** Alcance de las bahías (unidades): a quién pueden reparar o reabastecer. */
    private static final int BAY_RANGE = 600;

    /**
     * Las bahías reparan menos y reabastecen (antes lo hacían la capital y la nave de apoyo con resupplyAmmo), con
     * alcance en unidades; la capital cambia su arma de corta distancia (3 baterías secundarias) por 2 bahías.
     */
    private void ensureServiceBays(WeaponRepository weapons, ShipClassRepository classes,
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

    /** Misión "Reabastecimiento": el grupo se queda donde está 12 ticks y las bahías le dan munición primero. */
    private void ensureResupplyMission(OrderTypeRepository repo) {
        if (repo.existsByCode(CombatEngine.RESUPPLY_ORDER_CODE)) {
            return;
        }
        OrderType o = new OrderType();
        o.setCode(CombatEngine.RESUPPLY_ORDER_CODE);
        o.setName("Reabastecimiento");
        o.setCategory(OrderCategory.MISSION);
        o.setMenuOrder(2);
        o.setBehavior(OrderBehavior.STANDARD);
        o.setMovementMode(MovementMode.ADVANCE);   // se queda en su sitio y combate con normalidad
        o.setCommitmentPercent(100);
        o.setDurationTurns(PATROL_TICKS);
        o.setCooldownTurns(0);
        o.setZoneOffset(0);
        o.setMaxZoneOffset(0);
        o.setAutoReturn(false);
        o.setInRandomPool(false);
        o.setPlayerSelectable(true);
        o.setCommandPointCost(0);
        o.setSideWide(false);
        repo.save(o);   // sin clases permitidas = todas
    }

    /**
     * Tácticas de las naves con bahías: qué hacen primero, reparar (la de por defecto) o dar munición. Al crearlas,
     * "Combate estándar" deja de ser la de por defecto de esas clases.
     */
    private void ensureServiceTactics(TacticRepository repo, ShipClassRepository classes) {
        for (String classCode : List.of("SUPPORT_SHIP", "CAPITAL")) {
            ShipClass c = classes.findByCode(classCode).orElse(null);
            if (c == null || repo.findByCode("REPAIR_FIRST_" + classCode).isPresent()) {
                continue;
            }
            repo.findByCode("STANDARD_" + classCode).ifPresent(t -> {
                t.setDefaultTactic(false);
                repo.save(t);
            });
            repo.save(serviceTactic("REPAIR_FIRST_" + classCode, "Prioridad: reparaciones",
                    "Sus bahías reparan primero; si no hay nada que reparar, reabastecen.", c,
                    ServicePriority.REPAIR, true));
            repo.save(serviceTactic("RESUPPLY_FIRST_" + classCode, "Prioridad: munición",
                    "Sus bahías reabastecen primero; si nadie necesita munición, reparan.", c,
                    ServicePriority.RESUPPLY, false));
        }
    }

    private static Tactic serviceTactic(String code, String name, String description, ShipClass c,
                                        ServicePriority priority, boolean byDefault) {
        Tactic t = new Tactic();
        t.setCode(code);
        t.setName(name);
        t.setDescription(description);
        t.setShipClass(c);
        t.setActivationTicks(12);
        t.setDefaultTactic(byDefault);
        t.setServicePriority(priority);
        return t;
    }

    /**
     * Velocidad de los misiles frente a las defensas (PROVISIONAL; referencia 100 = el torpedo): { código, velocidad }.
     * El misil ligero es más difícil de derribar (×0,67) y el torpedo, la referencia. Solo si aún no tienen.
     */
    private static final List<Object[]> MISSILE_SPEEDS = List.of(
            new Object[] { "LIGHT_MISSILE", 150.0 },
            new Object[] { "HEAVY_MISSILE", 125.0 },
            new Object[] { "TORPEDO", 100.0 });

    private void ensureMissileSpeeds(WeaponRepository repo) {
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
    private static final List<Object[]> FLIGHT_MISSILE_SPEEDS = List.of(
            new Object[] { "LIGHT_MISSILE", 150.0, 340.0 },
            new Object[] { "HEAVY_MISSILE", 125.0, 300.0 },
            new Object[] { "TORPEDO", 100.0, 250.0 });

    private void ensureFlightMissileSpeeds(WeaponRepository repo) {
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
    private static final List<Object[]> AMMO_RESERVES = List.of(
            new Object[] { "AUTOCANNON", 24, 120 },
            new Object[] { "LIGHT_MISSILE", 4, 12 },
            new Object[] { "ASSAULT_CANNON", 24, 72 },
            new Object[] { "TORPEDO", 1, 2 },
            new Object[] { "ANTI_AIR", 96, 480 },
            new Object[] { "HEAVY_CANNON", 36, 360 },
            new Object[] { "MEDIUM_CANNON", 100, 1000 },
            new Object[] { "ARTILLERY", 100, 1000 },
            new Object[] { "SECONDARY_BATTERY", 100, 1000 },
            new Object[] { "MAIN_BATTERY", 100, 1000 },
            new Object[] { "HEAVY_BATTERY", 100, 1000 },
            new Object[] { "SERVICE_BAY", 100, 1000 });

    /**
     * Esquive nuevo (velocidad del proyectil para lejos, seguimiento para cerca; el giro se quitó): { código, proyectil
     * anterior, seguimiento anterior, proyectil, seguimiento }. La distancia ideal es √(proyectil / seguimiento) - 1
     * pasos y cada arma acierta ~85 % de esquive a su blanco preferido a crucero en ella. Solo si siguen los anteriores.
     */
    private static final Object[][] DODGE_PROFILES = {
            { "AUTOCANNON", 20.0, 2.0, 40.0, 40.0 },          // pegado, contra cazas
            { "ANTI_AIR", 20.0, 2.0, 40.0, 40.0 },
            { "ASSAULT_CANNON", 8.0, 2.0, 6.0, 6.0 },         // pegado, contra medianas
            { "MEDIUM_CANNON", 6.0, 2.0, 12.0, 3.0 },         // ~330 u
            { "SECONDARY_BATTERY", 6.0, 2.0, 12.0, 3.0 },
            { "HEAVY_CANNON", 4.0, 2.0, 18.0, 2.0 },          // ~670 u
            { "ARTILLERY", 2.0, 8.0, 5.6, 0.35 },             // ~1000 u, contra cruceros
            { "MAIN_BATTERY", 3.0, 8.0, 5.2, 0.22 },          // ~1290 u
            { "HEAVY_BATTERY", 2.0, 4.5, 3.3, 0.35 } };       // ~690 u

    /**
     * Firma mínima de cada arma: la firma de detección de un grupo normal de su blanco preferido (la flota de prueba:
     * 40 cazas ligeros 276, 8 destructores 3340, 5 cruceros 5280, capital 11700, 3 acorazados 19700), así que ×1 es lo
     * normal. Solo si sigue a 0 o igual a su resolución (el primer valor sembrado).
     */
    private static final Map<String, Double> MIN_SIGNATURES = Map.of(
            "AUTOCANNON", 280.0, "ANTI_AIR", 280.0,
            "ASSAULT_CANNON", 3300.0, "MEDIUM_CANNON", 3300.0, "SECONDARY_BATTERY", 3300.0, "HEAVY_CANNON", 3300.0,
            "ARTILLERY", 5300.0, "MAIN_BATTERY", 12000.0, "HEAVY_BATTERY", 12000.0);

    /** Prioridad como blanco de cada clase (naves de apoyo y capital), solo en las que siguen sin valor (0). */
    private static final Map<String, Double> TARGET_PRIORITIES = Map.of("SUPPORT_SHIP", 1.5, "CAPITAL", 1.5);

    private void ensureTargetPriorities(ShipClassRepository repo) {
        for (ShipClass c : repo.findAll()) {
            if (c.getTargetPriority() <= 0) {
                c.setTargetPriority(TARGET_PRIORITIES.getOrDefault(c.getCode(), 1.0));
                repo.save(c);
            }
        }
    }

    /** Perfil de esquive nuevo (DODGE_PROFILES) y firma mínima de cada arma (MIN_SIGNATURES). */
    private void ensureDodgeProfiles(WeaponRepository repo) {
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

    private void ensureAmmoReserves(WeaponRepository repo) {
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
    private static final List<Object[]> WEAPON_LOCKS = List.of(
            new Object[] { "LIGHT_MISSILE", 3.0, 0.5 },
            new Object[] { "HEAVY_MISSILE", 5.0, 0.7 },
            new Object[] { "TORPEDO", 6.0, 0.7 });

    private void ensureWeaponLocks(WeaponRepository repo) {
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
        ship(classes, "SUPPORT_SHIP", "Nave de apoyo", 1560, 900, 140, 20, 18, 50, 60, 0.3);
        ShipClass c = classes.findByCode("SUPPORT_SHIP").orElseThrow();
        c.setSize(ShipSize.MEDIUM);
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
            w.setRangeUnits(BattleSchemaCleanup.unitsForZones(1));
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
        w.setLockThreshold(p[4]);
        w.setRangeUnits(BattleSchemaCleanup.unitsForZones((int) p[5]));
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
            if (w.getProjectileSpeed() <= 0 && w.getResolution() <= 0 && WEAPON_PROFILES.containsKey(w.getCode())) {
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
     * Delación por disparo (% de lo que le falta al enemigo hasta el tope que cierra cada disparo) y su tope.
     * Más grande el arma, más delata cada disparo. Los cañones delatan hasta Analizando (60); los misiles, hasta
     * Posicionando (45).
     */
    private static final Map<String, double[]> WEAPON_REVEAL = Map.ofEntries(
            Map.entry("AUTOCANNON",        new double[] { 1, 60 }),
            Map.entry("ANTI_AIR",          new double[] { 1, 60 }),
            Map.entry("ASSAULT_CANNON",    new double[] { 2, 60 }),
            Map.entry("MEDIUM_CANNON",     new double[] { 3, 60 }),
            Map.entry("SECONDARY_BATTERY", new double[] { 3, 60 }),
            Map.entry("HEAVY_CANNON",      new double[] { 4, 60 }),
            Map.entry("ARTILLERY",         new double[] { 8, 60 }),
            Map.entry("HEAVY_BATTERY",     new double[] { 10, 60 }),
            Map.entry("MAIN_BATTERY",      new double[] { 12, 60 }),
            Map.entry("LIGHT_MISSILE",     new double[] { 3, 45 }),
            Map.entry("HEAVY_MISSILE",     new double[] { 5, 45 }),
            Map.entry("TORPEDO",           new double[] { 6, 45 }));

    /**
     * Delación por andanada (puntos) que se convierte en delación por disparo (% del hueco hasta el tope): el valor
     * antiguo de cada arma, tal y como estaba sembrado o escalado. Solo cambia las que siguen con él.
     */
    private static final Map<String, double[]> OLD_VOLLEY_REVEAL = Map.ofEntries(
            Map.entry("AUTOCANNON", new double[] { 2 }), Map.entry("ANTI_AIR", new double[] { 2 }),
            Map.entry("MEDIUM_CANNON", new double[] { 4 }), Map.entry("SECONDARY_BATTERY", new double[] { 4 }),
            Map.entry("HEAVY_CANNON", new double[] { 5 }), Map.entry("ARTILLERY", new double[] { 15 }),
            Map.entry("HEAVY_BATTERY", new double[] { 11 }), Map.entry("MAIN_BATTERY", new double[] { 18 }),
            Map.entry("LIGHT_MISSILE", new double[] { 5 }), Map.entry("TORPEDO", new double[] { 5 }));

    /**
     * Reequilibrio con el escudo, la dureza y el blindaje nuevos (tabla de equilibrio al 100 % con el crucero de
     * referencia): casco, escudo y regeneración de cada clase { antes, después } y daño de cada arma. Solo cambia los
     * valores que siguen siendo los de antes; el crucero, sus armas y el torpedo no cambian.
     */
    private static final Map<String, int[][]> IMPACT_REBALANCE_CLASSES = Map.of(
            "HEAVY_FIGHTER", new int[][] { { 1100, 35, 17 }, { 840, 90, 13 } },
            "DESTROYER",     new int[][] { { 2800, 1200, 160 }, { 3500, 1500, 200 } },
            "SUPPORT_SHIP",  new int[][] { { 16000, 9200, 1100 }, { 21000, 12000, 1400 } },
            "BATTLESHIP",    new int[][] { { 45000, 17000, 580 }, { 57000, 22000, 740 } },
            "CAPITAL",       new int[][] { { 24000, 29000, 1600 }, { 34000, 41000, 2300 } });
    private static final Map<String, double[]> IMPACT_REBALANCE_WEAPONS = Map.of(
            "AUTOCANNON",        new double[] { 13, 18 },
            "LIGHT_MISSILE",     new double[] { 65, 90 },
            "ASSAULT_CANNON",    new double[] { 77, 130 },
            "ANTI_AIR",          new double[] { 20, 21 },
            "HEAVY_CANNON",      new double[] { 300, 320 },
            "SECONDARY_BATTERY", new double[] { 310, 270 },
            "MAIN_BATTERY",      new double[] { 1900, 1600 },
            "HEAVY_BATTERY",     new double[] { 1200, 1500 });

    /**
     * Bengalas: { código, nombre, probabilidad de desviar un misil lanzado contra su grupo }. La de cada caza es la que
     * tenía el caza ligero de defensa antimisil propia; los dos cazas llevan la misma. Cargador 2, recarga 0 y 2 en
     * reserva; se reponen con el reabastecimiento como las demás armas, a 1 suministro cada una.
     */
    private static final Object[][] FLARES = { { "FLARES", "Bengalas", 0.80 } };
    private static final int FLARES_MAGAZINE = 2;
    private static final int FLARES_RESERVE = 2;
    private static final double FLARES_COST = 1;

    /** Tercera ranura de cada clase: { arma, monturas }. Las clases ya no tienen defensa antimisil propia. */
    private static final Map<String, Object[]> THIRD_SLOT = Map.of(
            "LIGHT_FIGHTER", new Object[] { "FLARES", 1 },
            "HEAVY_FIGHTER", new Object[] { "FLARES", 1 },
            "DESTROYER",     new Object[] { "ASSAULT_CANNON", 1 },
            "CRUISER",       new Object[] { "ANTI_AIR", 1 },
            "BATTLESHIP",    new Object[] { "ANTI_AIR", 1 },
            "CAPITAL",       new Object[] { "MEDIUM_CANNON", 1 },
            "SUPPORT_SHIP",  new Object[] { "ASSAULT_CANNON", 1 });

    /** Armas retiradas del catálogo: se borran de la BD si ninguna clase las lleva montadas. */
    private static final List<String> REMOVED_WEAPONS = List.of("FLARES_HEAVY");

    /** Borra las armas de REMOVED_WEAPONS que sigan en la BD y no estén montadas (por id: sin sesión abierta). */
    private void ensureRemovedWeapons(WeaponRepository weapons, ShipClassWeaponRepository loadouts) {
        for (String code : REMOVED_WEAPONS) {
            weapons.findByCode(code).ifPresent(w -> {
                boolean mounted = loadouts.findAll().stream().anyMatch(l -> l.getWeapon().getId().equals(w.getId()));
                if (!mounted) {
                    weapons.delete(w);
                }
            });
        }
    }

    /** Crea las bengalas y monta la tercera ranura en las clases que aún no la tienen. */
    private void ensureThirdSlot(ShipClassRepository classes, WeaponRepository weapons,
                                 ShipClassWeaponRepository loadouts) {
        for (Object[] f : FLARES) {
            if (weapons.findByCode((String) f[0]).isPresent()) {
                continue;
            }
            Weapon w = new Weapon();
            w.setCode((String) f[0]);
            w.setName((String) f[1]);
            w.setDamage(0);
            w.setPenetration(0);
            w.setRangeUnits(0);
            w.setCooldownTurns(0);
            w.setInterceptable(false);
            w.setInterceptCapacity(0);
            w.setMinIntel(IntelLevel.CONTACT.threshold());
            w.setSelfDefense((Double) f[2]);
            w.setMagazineSize(FLARES_MAGAZINE);
            w.setAmmoCapacity(FLARES_RESERVE);
            w.setAmmoCost(FLARES_COST);
            w.setRevealGain(0);
            weapons.save(w);
        }
        THIRD_SLOT.forEach((classCode, v) -> classes.findByCode(classCode).ifPresent(c -> {
            boolean hasThird = loadouts.findByShipClassId(c.getId()).stream().anyMatch(l -> l.getSlot() == 3);
            Weapon w = weapons.findByCode((String) v[0]).orElse(null);
            if (hasThird || w == null) {
                return;
            }
            ShipClassWeapon l = new ShipClassWeapon();
            l.setShipClass(c);
            l.setWeapon(w);
            l.setSlot(3);
            l.setMounts((Integer) v[1]);
            loadouts.save(l);
        }));
    }

    private void ensureImpactRebalance(ShipClassRepository classRepo, WeaponRepository weaponRepo) {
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

    private void ensureRevealPerShot(WeaponRepository repo) {
        for (Weapon w : repo.findAll()) {
            double[] old = OLD_VOLLEY_REVEAL.get(w.getCode());
            double[] now = WEAPON_REVEAL.get(w.getCode());
            if (old == null || now == null) {
                continue;
            }
            for (double o : old) {
                if (Math.abs(w.getRevealGain() - o) < 1e-9) {
                    w.setRevealGain(now[0]);
                    repo.save(w);
                    break;
                }
            }
        }
    }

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
     * con firma ×0,7 y la adquisición ×2,5 solo en destino. Idempotente.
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
     * Reconocimiento encubierto: no inicia ataques y fracasa si lo detectan. Se aplica una vez
     * (mientras no sea encubierta). El compromiso pasa de 20 a 25 %: 20 no es una de las opciones (25/50/75/100),
     * así que la orden nunca se podía elegir.
     */
    private void ensureReconCovert(OrderTypeRepository repo) {
        repo.findByCode("RECON").ifPresent(o -> {
            if (!o.isCovert()) {
                o.setCovert(true);
                o.setCommitmentPercent(Math.max(o.getCommitmentPercent(), 25));
                repo.save(o);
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

    /**
     * Estrategias en rediseño: solo se ofrece la de por defecto (Patrullas de combate) y ninguna tiene efectos. Se
     * borran sus modificadores (después de los pasos que los ponen: en cada arranque queda sin ninguno).
     */
    private void ensureStrategiesWithoutEffects(StrategyTypeRepository repo, StrategyTypeModifierRepository modRepo) {
        for (StrategyType t : repo.findAll()) {
            modRepo.deleteAll(modRepo.findByStrategyTypeId(t.getId()));
        }
        repo.findByCode("COMBAT_PATROLS").filter(t -> !STRATEGY_PLACEHOLDER.equals(t.getDescription())).ifPresent(t -> {
            t.setDescription(STRATEGY_PLACEHOLDER);
            repo.save(t);
        });
    }

    /**
     * Movimientos (Mantener posición, Avanzar, Repliegue y Retirada): los tienen todas las naves y, por ahora, sin
     * bonificaciones. El Avance pasa a llamarse Avanzar.
     */
    private void ensureMovementOrders(OrderTypeRepository repo, OrderTypeModifierRepository modRepo) {
        for (String code : List.of("HOLD", "ADVANCE", "FALL_BACK", "WITHDRAW")) {
            repo.findByCode(code).ifPresent(o -> {
                modRepo.deleteAll(modRepo.findByOrderTypeId(o.getId()));
                if ("ADVANCE".equals(code) && "Avance".equals(o.getName())) {
                    o.setName("Avanzar");
                    repo.save(o);
                }
            });
        }
    }

    /**
     * Misión de relleno: Patrullar, para todas las naves y sin modificaciones. El grupo se queda donde está, en misión
     * y combatiendo con normalidad, durante PATROL_TICKS; se cancela con la Retirada. Sin enfriamiento.
     */
    private void ensurePatrolMission(OrderTypeRepository repo) {
        if (repo.existsByCode("PATROL")) {
            return;
        }
        OrderType o = new OrderType();
        o.setCode("PATROL");
        o.setName("Patrullar");
        o.setBehavior(OrderBehavior.STANDARD);
        o.setMovementMode(MovementMode.ADVANCE);   // combate con normalidad
        o.setCommitmentPercent(100);
        o.setDurationTurns(PATROL_TICKS);
        o.setCooldownTurns(0);
        o.setZoneOffset(0);
        o.setMaxZoneOffset(0);
        o.setAutoReturn(false);
        o.setInRandomPool(false);
        o.setPlayerSelectable(true);
        o.setCommandPointCost(0);
        o.setSideWide(false);
        repo.save(o);   // sin clases permitidas = todas
    }

    private static final int PATROL_TICKS = 12;

    /**
     * Categoría y posición en el menú de las órdenes que se ofrecen. Las que no salen aquí se quedan sin categoría:
     * son las antiguas, en rediseño, y no se ofrecen ni se admiten (BattleRules.orderEnabled).
     */
    private static final List<Object[]> ORDER_CATEGORIES = List.of(
            new Object[] { "HOLD", OrderCategory.MOVEMENT, 1 },
            new Object[] { "ADVANCE", OrderCategory.MOVEMENT, 2 },
            new Object[] { "FALL_BACK", OrderCategory.MOVEMENT, 3 },
            new Object[] { "WITHDRAW", OrderCategory.MOVEMENT, 4 },
            new Object[] { "PATROL", OrderCategory.MISSION, 1 },
            new Object[] { CombatEngine.RESUPPLY_ORDER_CODE, OrderCategory.MISSION, 2 },
            new Object[] { "REINFORCE", OrderCategory.GROUPS, 1 });

    private void ensureOrderCategories(OrderTypeRepository repo) {
        for (Object[] row : ORDER_CATEGORIES) {
            OrderCategory category = (OrderCategory) row[1];
            int menuOrder = (Integer) row[2];
            repo.findByCode((String) row[0])
                    .filter(o -> o.getCategory() != category || o.getMenuOrder() != menuOrder)
                    .ifPresent(o -> {
                        o.setCategory(category);
                        o.setMenuOrder(menuOrder);
                        repo.save(o);
                    });
        }
    }

    /** Táctica de relleno de cada clase: "Combate estándar", sin bonificaciones, la de por defecto. */
    private void ensureStandardTactics(TacticRepository repo, ShipClassRepository classes) {
        for (ShipClass c : classes.findAll()) {
            String code = "STANDARD_" + c.getCode();
            if (repo.findByCode(code).isPresent()) {
                continue;
            }
            Tactic t = new Tactic();
            t.setCode(code);
            t.setName("Combate estándar");
            t.setDescription("Sin bonificaciones por ahora: las tácticas de cada nave se están diseñando.");
            t.setShipClass(c);
            t.setActivationTicks(12);
            t.setDefaultTactic(true);
            repo.save(t);
        }
    }

    private static final String STRATEGY_PLACEHOLDER = "Sin efectos por ahora: las estrategias se están rediseñando.";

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

    private void zone(BattleZoneRepository repo, int axis, String code, String name) {
        BattleZone z = new BattleZone();
        z.setAxisIndex(axis);
        z.setCode(code);
        z.setName(name);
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
