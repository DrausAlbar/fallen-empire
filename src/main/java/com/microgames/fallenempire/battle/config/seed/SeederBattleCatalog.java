package com.microgames.fallenempire.battle.config.seed;

import com.microgames.fallenempire.battle.repository.BattleSettingsRepository;
import com.microgames.fallenempire.battle.repository.BattleZoneRepository;
import com.microgames.fallenempire.battle.repository.EquipmentRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeModifierRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeRepository;
import com.microgames.fallenempire.battle.repository.ShipClassEquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.StrategyTypeModifierRepository;
import com.microgames.fallenempire.battle.repository.StrategyTypeRepository;
import com.microgames.fallenempire.battle.repository.TacticRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Datos iniciales del catálogo de batalla. Todos los números son PROVISIONALES:
 * se ajustarán con el simulador de equilibrio. Cada bloque solo se carga si su
 * tabla está vacía, así que cambiar un valor aquí no pisa lo que ya esté en la BD.
 * Las estrategias quedan sin efectos a propósito.
 *
 * Las órdenes que se añaden después de la primera carga (REINFORCE, ADVANCE) se crean con un bloque "asegurar":
 * solo se insertan si no existen, así aparecen también en una BD ya poblada.
 *
 * Aquí solo está el orden de ejecución, que no se cambia: los datos de una BD vacía están en CatalogBaseline y los
 * pasos ensure* (idempotentes, en orden cronológico) en una clase por tema: WeaponMigrations, ShipClassMigrations,
 * BalanceMigrations, LoadoutMigrations, SupportShipMigrations, PropulsionMigrations, SensorMigrations,
 * FireControlMigrations, OrderMigrations, StrategyMigrations, TacticMigrations, BattleSettingsMigrations y
 * CodeMigrations. Un paso nuevo va al final de la lista, en la clase de su tema. Huella: SeederGoldenTest.
 */
@Configuration
public class SeederBattleCatalog {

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
            CatalogBaseline.seedZones(zones);
            if (weapons.count() == 0) {
                CatalogBaseline.seedWeapons(weapons);
            }
            if (classes.count() == 0) {
                CatalogBaseline.seedClasses(classes);
            }
            if (loadouts.count() == 0) {
                CatalogBaseline.seedLoadouts(loadouts, classes, weapons);
            }
            if (orders.count() == 0) {
                CatalogBaseline.seedOrders(orders, orderModifiers, classes);
            }
            CodeMigrations.normalizeCodes(weapons, orders);
            OrderMigrations.ensureStructuralOrders(orders);
            OrderMigrations.ensureAdvanceOrder(orders, orderModifiers);
            ShipClassMigrations.ensureShipSizes(classes);
            WeaponMigrations.ensureWeaponProfiles(weapons);
            LoadoutMigrations.ensureLoadoutSlots(classes, weapons, loadouts);
            OrderMigrations.ensurePlayerOrders(orders);
            WeaponMigrations.ensureWeaponNamesAndCooldowns(weapons);
            BalanceMigrations.ensureRevaluation(classes, weapons);
            WeaponMigrations.ensureWeaponEmission(weapons);
            LoadoutMigrations.ensureFighterEvasionAndSingleMissile(classes, loadouts, weapons);
            ShipClassMigrations.ensureShieldNerf(classes);
            StrategyMigrations.ensureCombatPatrols(strategyTypes, strategyModifiers);
            StrategyMigrations.ensureBaseStrategy(strategyTypes, strategyModifiers);
            StrategyMigrations.ensureFocusedFire(strategyTypes, strategyModifiers);
            StrategyMigrations.ensureEvasiveManeuvers(strategyTypes, strategyModifiers);
            StrategyMigrations.ensureAimAndFire(strategyTypes, strategyModifiers);
            StrategyMigrations.ensureStrategies(strategyTypes, strategyModifiers);
            StrategyMigrations.ensureFreeStrategies(strategyTypes);
            StrategyMigrations.ensureStrategiesWithoutEffects(strategyTypes, strategyModifiers);
            OrderMigrations.ensureMovementOrders(orders, orderModifiers);
            TacticMigrations.ensureStandardTactics(tactics, classes);
            OrderMigrations.ensurePatrolMission(orders);
            OrderMigrations.ensureOrderCategories(orders);
            SupportShipMigrations.ensureSupportShip(classes, weapons, loadouts);
            OrderMigrations.removeObsoleteOrders(orders, orderModifiers);
            ShipClassMigrations.ensureLowerShieldRegenAndFighterMissileDefense(classes);
            ShipClassMigrations.ensureSignatures(classes);
            BalanceMigrations.ensureAimSystem(classes, weapons);
            ShipClassMigrations.ensureBigShipsLife(classes);
            ShipClassMigrations.ensureLightFighterValue(classes);
            ShipClassMigrations.ensureSmallShipManeuverability(classes);
            ShipClassMigrations.ensureShipValues(classes);
            ShipClassMigrations.ensureCruiserRole(classes);
            WeaponMigrations.ensureWeaponDamageRebalance(weapons);
            LoadoutMigrations.ensureLoadoutRebalance(classes, weapons, loadouts);
            ShipClassMigrations.ensureLifeForNewDamage(classes);
            PropulsionMigrations.ensurePropulsion(classes, equipment, classEquipment);
            PropulsionMigrations.ensureAfterburners(equipment);
            PropulsionMigrations.ensureEmergencyManeuvers(equipment);
            BattleSettingsMigrations.ensureBattleSettings(battleSettings);
            WeaponMigrations.ensureAmmoCosts(weapons);
            FireControlMigrations.ensureGenericFireControl(classes, equipment, classEquipment);
            SensorMigrations.ensureGenericSensors(classes, equipment, classEquipment);
            SensorMigrations.ensureIntelSensors(equipment);
            SensorMigrations.ensureSensorPower(equipment);
            SensorMigrations.ensureRadarSensors(equipment);
            SensorMigrations.ensurePassiveSensors(equipment);
            FireControlMigrations.ensureGroupFireControl(classes, equipment, classEquipment);
            FireControlMigrations.ensureFireControlProfiles(classes, equipment, classEquipment);
            FireControlMigrations.ensureTrackTypes(equipment);
            FireControlMigrations.ensureBombingFireControl(classes, equipment, classEquipment);
            WeaponMigrations.ensureWeaponLocks(weapons);
            SupportShipMigrations.ensureServiceBays(weapons, classes, loadouts);
            OrderMigrations.ensureResupplyMission(orders);
            OrderMigrations.ensureReconnaissanceMission(orders, classes);
            OrderMigrations.ensureBombingMission(orders, classes);
            TacticMigrations.ensureServiceTactics(tactics, classes);
            WeaponMigrations.ensureMissileSpeeds(weapons);
            WeaponMigrations.ensureAmmoReserves(weapons);
            WeaponMigrations.ensureDodgeProfiles(weapons);
            ShipClassMigrations.ensureTargetPriorities(classes);
            BalanceMigrations.ensureImpactRebalance(classes, weapons);
            SignatureScale.apply(classes, weapons, loadouts, equipment);   // ensureSignatureScale
            LoadoutMigrations.ensureThirdSlot(classes, weapons, loadouts);
            WeaponMigrations.ensureFlightMissileSpeeds(weapons);
            WeaponMigrations.ensureRemovedWeapons(weapons, loadouts);
            PropulsionMigrations.syncShipComponents(classes, equipment, classEquipment, loadouts);
        };
    }
}
