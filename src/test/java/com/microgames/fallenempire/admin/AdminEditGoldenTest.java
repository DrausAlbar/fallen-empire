package com.microgames.fallenempire.admin;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.config.seed.SeededCatalog;
import com.microgames.fallenempire.battle.entities.Equipment;
import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.repository.BattleSettingsRepository;
import com.microgames.fallenempire.battle.repository.EquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassEquipmentRepository;
import com.microgames.fallenempire.battle.repository.ShipClassRepository;
import com.microgames.fallenempire.battle.repository.ShipClassWeaponRepository;
import com.microgames.fallenempire.battle.repository.WeaponRepository;
import com.microgames.fallenempire.testsupport.EntityDump;
import com.microgames.fallenempire.testsupport.GoldenFiles;

/**
 * Huella de la edición de la herramienta (AdminEditService) sobre el catálogo real sembrado en memoria: el formulario
 * de cada clase, arma y pieza de equipamiento; guardar los mismos valores que muestra (y cómo queda la fila); y
 * guardar un valor que no es un número (los errores que da). Protege la fase 10.3 (los campos pasan a sus clases).
 */
class AdminEditGoldenTest {

    @Test
    void editingWorksTheSame() throws Exception {
        SeededCatalog cat = new SeededCatalog();
        AdminEditService s = new AdminEditService(cat.classes.repository(ShipClassRepository.class),
                cat.weapons.repository(WeaponRepository.class), cat.loadouts.repository(ShipClassWeaponRepository.class),
                cat.equipment.repository(EquipmentRepository.class),
                cat.classEquipment.repository(ShipClassEquipmentRepository.class),
                cat.settings.repository(BattleSettingsRepository.class));
        StringBuilder out = new StringBuilder();
        out.append("== nav\n").append(s.shipNav("CRUISER")).append('\n').append(s.weaponNav("TORPEDO")).append('\n')
                .append(s.equipmentNav(null, null)).append('\n');
        out.append("== initialSupplies ").append(s.initialSupplies()).append('\n');
        for (ShipClass c : sorted(cat.classes.rows(), ShipClass::getCode)) {
            AdminView.ShipEdit edit = s.ship(c.getCode());
            out.append("\n== ship ").append(c.getCode()).append('\n').append(edit).append('\n');
            out.append("  mismos valores → ").append(s.saveShip(c.getCode(), form(edit.groups()))).append('\n');
            out.append("  fila → ").append(EntityDump.row(c)).append('\n');
            out.append("  valor erróneo → ").append(s.saveShip(c.getCode(), broken(edit.groups()))).append('\n');
        }
        for (Weapon w : sorted(cat.weapons.rows(), Weapon::getCode)) {
            AdminView.WeaponEdit edit = s.weapon(w.getCode());
            out.append("\n== weapon ").append(w.getCode()).append('\n').append(edit).append('\n');
            out.append("  mismos valores → ").append(s.saveWeapon(w.getCode(), form(edit.groups()))).append('\n');
            out.append("  fila → ").append(EntityDump.row(w)).append('\n');
            out.append("  valor erróneo → ").append(s.saveWeapon(w.getCode(), broken(edit.groups()))).append('\n');
        }
        for (Equipment e : sorted(cat.equipment.rows(), Equipment::getCode)) {
            AdminView.EquipmentEdit edit = s.equipmentPiece(e.getCode());
            out.append("\n== equipment ").append(e.getCode()).append('\n').append(edit).append('\n');
            out.append("  mismos valores → ").append(s.saveEquipment(e.getCode(), form(edit.groups()))).append('\n');
            out.append("  fila → ").append(EntityDump.row(e)).append('\n');
            out.append("  valor erróneo → ").append(s.saveEquipment(e.getCode(), broken(edit.groups()))).append('\n');
        }
        out.append("\n== settings 2500 → ").append(s.saveSettings(Map.of("initialSupplies", "2500")))
                .append(' ').append(s.initialSupplies()).append('\n');
        out.append("== settings abc → ").append(s.saveSettings(Map.of("initialSupplies", "abc"))).append('\n');
        GoldenFiles.check("admin-edit", out.toString());
    }

    private static <T> List<T> sorted(List<T> rows, java.util.function.Function<T, String> code) {
        return rows.stream().sorted(Comparator.comparing(code)).toList();
    }

    /** El formulario tal como lo enviaría el navegador sin tocar nada (las casillas apagadas no se envían). */
    private static Map<String, String> form(List<AdminView.EditGroup> groups) {
        Map<String, String> form = new LinkedHashMap<>();
        for (AdminView.EditGroup g : groups) {
            for (AdminView.EditField f : g.fields()) {
                if (!"bool".equals(f.kind()) || "true".equals(f.value())) {
                    form.put(f.key(), f.value() == null ? "" : f.value());
                }
            }
        }
        return form;
    }

    /** Igual, pero con el primer campo numérico cambiado por un texto. */
    private static Map<String, String> broken(List<AdminView.EditGroup> groups) {
        Map<String, String> form = form(groups);
        for (AdminView.EditGroup g : groups) {
            for (AdminView.EditField f : g.fields()) {
                if ("int".equals(f.kind()) || "decimal".equals(f.kind())) {
                    form.put(f.key(), "abc");
                    return form;
                }
            }
        }
        return form;
    }
}
