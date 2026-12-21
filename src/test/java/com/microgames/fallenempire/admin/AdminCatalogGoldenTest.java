package com.microgames.fallenempire.admin;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.config.seed.SeededCatalog;
import com.microgames.fallenempire.battle.entities.EquipmentType;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.EquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassEquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;
import com.microgames.fallenempire.testsupport.GoldenFiles;

/**
 * Huella de lo que calcula la herramienta sobre el catálogo real (sembrado en memoria): resumen de valor, matrices,
 * armas, simuladores, equipamiento y tablas de cada arma. Protege la fase 10.2 (partir AdminCatalogService): mover
 * una pieza no cambia ni un número.
 */
class AdminCatalogGoldenTest {

    @Test
    void theToolComputesTheSame() throws Exception {
        SeededCatalog cat = new SeededCatalog();
        AdminCatalogService s = new AdminCatalogService(cat.classes.repository(ShipClassRepository.class),
                cat.weapons.repository(WeaponRepository.class), cat.loadouts.repository(ShipClassWeaponRepository.class),
                cat.equipment.repository(EquipmentRepository.class),
                cat.classEquipment.repository(ShipClassEquipmentRepository.class));
        StringBuilder out = new StringBuilder();
        list(out, "values", s.values());
        list(out, "hitMatrix", s.hitMatrix());
        list(out, "killMatrix", s.killMatrix());
        list(out, "classColumns", s.classColumns());
        list(out, "weapons", s.weapons());
        list(out, "simulatorTargets", s.simulatorTargets());
        list(out, "simulatorIntelOptions", s.simulatorIntelOptions());
        out.append("\n== duelRange\n").append(s.duelRange()).append('\n');
        list(out, "equipment", s.equipment());
        for (EquipmentType t : EquipmentType.values()) {
            list(out, "equipmentTabs " + t, s.equipmentTabs(t.name()));
        }
        list(out, "infoOptions", s.infoOptions(IntelLevel.ANALYZING));
        List<Weapon> weapons = cat.weapons.rows().stream().sorted((a, b) -> a.getCode().compareTo(b.getCode())).toList();
        List<ShipClass> classes = cat.classes.rows().stream().sorted((a, b) -> a.getCode().compareTo(b.getCode())).toList();
        for (Weapon w : weapons) {
            list(out, "weaponOptions " + w.getCode(), s.weaponOptions(w.getCode()));
            out.append("\n== weapon ").append(w.getCode()).append(" → ")
                    .append(s.weapon(w.getCode()) == null ? null : s.weapon(w.getCode()).getCode()).append('\n');
            for (IntelLevel l : List.of(IntelLevel.POSITIONING, IntelLevel.ANALYZING)) {
                list(out, "hitTable " + w.getCode() + " " + l, s.hitTable(w, l));
            }
            list(out, "damageTable " + w.getCode(), s.damageTable(w));
            for (ShipClass c : classes) {
                out.append("\n== simulate ").append(w.getCode()).append(" → ").append(c.getCode()).append('\n')
                        .append(s.simulate(w.getCode(), c.getCode(), 1, 0, 0, "REFERENCE")).append('\n')
                        .append(s.simulate(w.getCode(), c.getCode(), 0, 0, 4, IntelLevel.ANALYZING.name())).append('\n');
            }
        }
        for (ShipClass a : classes) {
            for (ShipClass b : classes) {
                out.append("\n== duel ").append(a.getCode()).append(" vs ").append(b.getCode()).append('\n')
                        .append(s.simulateDuel(a.getCode(), 3, b.getCode(), 3, 1, "REFERENCE")).append('\n');
            }
        }
        GoldenFiles.check("admin", out.toString());
    }

    private static void list(StringBuilder out, String title, List<?> rows) {
        out.append("\n== ").append(title).append(" (").append(rows.size()).append(")\n");
        rows.forEach(r -> out.append(r).append('\n'));
    }
}
