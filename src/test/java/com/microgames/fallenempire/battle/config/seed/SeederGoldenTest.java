package com.microgames.fallenempire.battle.config.seed;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.junit.jupiter.api.Test;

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
import com.microgames.fallenempire.testsupport.EntityDump;
import com.microgames.fallenempire.testsupport.GoldenFiles;
import com.microgames.fallenempire.testsupport.MemoryTable;

/**
 * Huella del seeder del catálogo de batalla (reestructuración, fase 8): lo ejecuta sobre tablas en memoria partiendo
 * de una base de datos vacía y vuelca todo el catálogo que deja. Después lo ejecuta otra vez sobre ese resultado,
 * como en cada arranque, y vuelca solo lo que cambia (debería ser nada). Mientras se reorganiza el seeder la huella no
 * se regenera: si cambia, la reorganización ha cambiado los datos.
 */
class SeederGoldenTest {

    /** Arranques que se prueban como mucho hasta que el catálogo deja de cambiar. */
    private static final int MAX_BOOTS = 6;

    private final MemoryTable<BattleZone> zones = new MemoryTable<>("zonas", 1);
    private final MemoryTable<Weapon> weapons = new MemoryTable<>("armas", 1);
    private final MemoryTable<ShipClass> classes = new MemoryTable<>("clases", 1);
    private final MemoryTable<ShipClassWeapon> loadouts = new MemoryTable<>("armas de cada clase", 1);
    private final MemoryTable<OrderType> orders = new MemoryTable<>("órdenes", 1);
    private final MemoryTable<OrderTypeModifier> orderModifiers = new MemoryTable<>("modificadores de órdenes", 1);
    private final MemoryTable<StrategyType> strategyTypes = new MemoryTable<>("estrategias", 1);
    private final MemoryTable<StrategyTypeModifier> strategyModifiers =
            new MemoryTable<>("modificadores de estrategias", 1);
    private final MemoryTable<Equipment> equipment = new MemoryTable<>("equipamiento", 1);
    private final MemoryTable<ShipClassEquipment> classEquipment = new MemoryTable<>("equipamiento de cada clase", 1);
    private final MemoryTable<BattleSettings> settings = new MemoryTable<>("ajustes de batalla", 1);
    private final MemoryTable<Tactic> tactics = new MemoryTable<>("tácticas", 1);

    private List<MemoryTable<?>> tables() {
        return List.of(zones, weapons, classes, loadouts, orders, orderModifiers, strategyTypes, strategyModifiers,
                equipment, classEquipment, settings, tactics);
    }

    @Test
    void elCatalogoSembradoNoCambia() throws Exception {
        seed();
        Map<String, String> first = snapshot();
        StringBuilder out = new StringBuilder("# Catálogo tras sembrar una base de datos vacía\n");
        tables().forEach(t -> {
            out.append("\n== ").append(t.name()).append(" (").append(t.rows().size()).append(")\n");
            // Sin su id y ordenadas: el seeder recorre algún Map.of, cuyo orden cambia en cada JVM, y los ids de esas
            // filas también (las referencias a otras tablas sí van por id).
            t.rows().stream().map(EntityDump::row).sorted().forEach(row -> out.append(row).append('\n'));
        });
        Map<String, String> before = first;
        for (int boot = 2; boot <= MAX_BOOTS; boot++) {
            seed();
            Map<String, String> after = snapshot();
            out.append("\n# Arranque ").append(boot).append(" sobre el catálogo anterior: lo que cambia\n");
            int changes = 0;
            for (String key : union(before, after)) {
                if (!Objects.equals(before.get(key), after.get(key))) {
                    changes++;
                    out.append(key).append("\n  ").append(changedFields(before.get(key), after.get(key))).append('\n');
                }
            }
            out.append(changes == 0 ? "(nada)\n" : changes + " filas cambian\n");
            if (changes == 0) {
                break;
            }
            before = after;
        }
        GoldenFiles.check("seed", out.toString());
    }

    private void seed() throws Exception {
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

    /** Cada fila de cada tabla, por "tabla#id". */
    private Map<String, String> snapshot() {
        Map<String, String> rows = new LinkedHashMap<>();
        for (MemoryTable<?> t : tables()) {
            for (Object r : t.rows()) {
                rows.put(t.name() + "#" + EntityDump.value(r).replaceAll("^.*#", ""), EntityDump.row(r));
            }
        }
        return rows;
    }

    /** Solo los campos que cambian: "campo antes→después" (fila nueva o borrada: entera). */
    private static String changedFields(String before, String after) {
        if (before == null || after == null) {
            return (before == null ? "nueva: " + after : "borrada: " + before);
        }
        Map<String, String> a = fields(before);
        Map<String, String> b = fields(after);
        StringBuilder sb = new StringBuilder();
        b.forEach((k, v) -> {
            if (!Objects.equals(a.get(k), v)) {
                sb.append(sb.isEmpty() ? "" : " ").append(k).append('=').append(a.get(k)).append('→').append(v);
            }
        });
        return sb.toString();
    }

    private static Map<String, String> fields(String row) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String part : row.split(" (?=[a-zA-Z0-9]+=)")) {
            int eq = part.indexOf('=');
            m.put(part.substring(0, eq), part.substring(eq + 1));
        }
        return m;
    }

    private static List<String> union(Map<String, String> a, Map<String, String> b) {
        LinkedHashMap<String, Boolean> keys = new LinkedHashMap<>();
        a.keySet().forEach(k -> keys.put(k, true));
        b.keySet().forEach(k -> keys.put(k, true));
        return List.copyOf(keys.keySet());
    }
}
