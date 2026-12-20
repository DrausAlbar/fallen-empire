package com.microgames.fallenempire.battle.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.microgames.fallenempire.battle.entities.ShipClass;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.ShipSize;
import com.microgames.fallenempire.battle.entities.Weapon;

/**
 * Datos de catálogo que necesita el motor, cargados una vez por turno (armas por clase, nave media de cada tamaño,
 * zonas).
 * Hay que construirlo dentro de una transacción: las relaciones de las entidades son lazy.
 */
public final class CombatCatalog {

    private final Map<Long, List<ShipClassWeapon>> loadouts = new HashMap<>();
    private final Map<ShipSize, SizeProfile> sizeProfiles = new EnumMap<>(ShipSize.class);

    /** Casco, escudo, dureza y blindaje por nave: de una clase o la media de las clases de un tamaño. */
    public record SizeProfile(double hull, double shield, double hardness, double armor) {
        public static SizeProfile of(ShipClass c) {
            return new SizeProfile(c.getHull(), c.getShield(), c.getShieldHardness(), c.getArmor());
        }
    }

    public CombatCatalog(List<ShipClassWeapon> allLoadouts) {
        for (ShipClassWeapon slot : allLoadouts) {
            loadouts.computeIfAbsent(slot.getShipClass().getId(), k -> new ArrayList<>()).add(slot);
        }
        for (List<ShipClassWeapon> slots : loadouts.values()) {
            slots.sort(Comparator.comparingInt(ShipClassWeapon::getSlot));
        }
        Map<ShipSize, List<ShipClass>> bySize = new EnumMap<>(ShipSize.class);
        Map<Long, ShipClass> classes = new TreeMap<>();
        for (ShipClassWeapon slot : allLoadouts) {
            classes.putIfAbsent(slot.getShipClass().getId(), slot.getShipClass());
        }
        for (ShipClass c : classes.values()) {
            if (c.getSize() != null) {
                bySize.computeIfAbsent(c.getSize(), k -> new ArrayList<>()).add(c);
            }
        }
        bySize.forEach((size, list) -> sizeProfiles.put(size, new SizeProfile(
                list.stream().mapToDouble(ShipClass::getHull).average().orElse(0),
                list.stream().mapToDouble(ShipClass::getShield).average().orElse(0),
                list.stream().mapToDouble(ShipClass::getShieldHardness).average().orElse(0),
                list.stream().mapToDouble(ShipClass::getArmor).average().orElse(0))));
    }

    /** El arma alcanza esa distancia (unidades del eje): hasta su alcance máximo. La bahía de servicio no dispara. */
    public boolean reaches(Weapon w, int distance) {
        return distance >= 0 && !w.isPassive() && distance <= w.getRangeUnits();
    }

    /**
     * Nave media del tamaño de la clase (media de las clases de ese tamaño con armamento): lo que se supone de un blanco
     * del que aún no se sabe la clase. Sin clases de ese tamaño, la propia.
     */
    public SizeProfile sizeProfile(ShipClass c) {
        SizeProfile p = c.getSize() == null ? null : sizeProfiles.get(c.getSize());
        return p != null ? p : SizeProfile.of(c);
    }

    /** Armas de la clase, ordenadas por ranura (1, 2). */
    public List<ShipClassWeapon> loadout(Long shipClassId) {
        return loadouts.getOrDefault(shipClassId, List.of());
    }
}
