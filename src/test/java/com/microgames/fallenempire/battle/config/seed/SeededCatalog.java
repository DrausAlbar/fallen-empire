package com.microgames.fallenempire.battle.config.seed;

import java.util.Comparator;

import com.microgames.fallenempire.battle.entities.BattleSettings;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.OrderTypeModifier;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassEquipment;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.StrategyType;
import com.microgames.fallenempire.battle.entities.StrategyTypeModifier;
import com.microgames.fallenempire.battle.entities.Tactic;
import com.microgames.fallenempire.battle.entities.Weapon;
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
import com.microgames.fallenempire.testsupport.MemoryTable;

/**
 * El catálogo real (el del seeder) en tablas en memoria, ya estable: se siembra BOOTS veces, porque una base de datos
 * vacía necesita dos arranques para quedar como la de producción (revisión n.º 6). Para pruebas que necesitan las
 * clases, armas y equipamiento de verdad sin base de datos.
 */
public final class SeededCatalog {

    /** Arranques hasta que el catálogo deja de cambiar (SeederGoldenTest: al tercero ya no cambia nada). */
    private static final int BOOTS = 3;

    public final MemoryTable<BattleZone> zones = new MemoryTable<>("zonas", 1);
    public final MemoryTable<Weapon> weapons = new MemoryTable<>("armas", 1);
    public final MemoryTable<ShipClass> classes = new MemoryTable<>("clases", 1);
    public final MemoryTable<ShipClassWeapon> loadouts = new MemoryTable<>("armas de cada clase", 1);
    public final MemoryTable<OrderType> orders = new MemoryTable<>("órdenes", 1);
    public final MemoryTable<OrderTypeModifier> orderModifiers = new MemoryTable<>("modificadores de órdenes", 1);
    public final MemoryTable<StrategyType> strategyTypes = new MemoryTable<>("estrategias", 1);
    public final MemoryTable<StrategyTypeModifier> strategyModifiers =
            new MemoryTable<>("modificadores de estrategias", 1);
    public final MemoryTable<Equipment> equipment = new MemoryTable<>("equipamiento", 1);
    public final MemoryTable<ShipClassEquipment> classEquipment = new MemoryTable<>("equipamiento de cada clase", 1);
    public final MemoryTable<BattleSettings> settings = new MemoryTable<>("ajustes de batalla", 1);
    public final MemoryTable<Tactic> tactics = new MemoryTable<>("tácticas", 1);

    public SeededCatalog() throws Exception {
        for (int i = 0; i < BOOTS; i++) {
            new SeederBattleCatalog().initBattleCatalog(
                    zones.repository(BattleZoneRepository.class),
                    weapons.repository(WeaponRepository.class),
                    classes.repository(ShipClassRepository.class),
                    loadouts.repository(ShipClassWeaponRepository.class),
                    orders.repository(OrderTypeRepository.class),
                    orderModifiers.repository(OrderTypeModifierRepository.class),
                    strategyTypes.repository(StrategyTypeRepository.class),
                    strategyModifiers.repository(StrategyTypeModifierRepository.class),
                    equipment.repository(EquipmentRepository.class),
                    classEquipment.repository(ShipClassEquipmentRepository.class),
                    settings.repository(BattleSettingsRepository.class),
                    tactics.repository(TacticRepository.class)).run();
        }
        // los ids de la tercera ranura dependen del orden de un Map.of del seeder: siempre los mismos aquí
        loadouts.renumber(Comparator.comparing((ShipClassWeapon l) -> l.getShipClass().getId())
                .thenComparingInt(ShipClassWeapon::getSlot));
    }
}
