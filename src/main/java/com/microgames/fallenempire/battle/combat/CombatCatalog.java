package com.microgames.fallenempire.battle.combat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.DamageMultiplier;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;
import com.microgames.fallenempire.battle.entities.WeaponRange;

/**
 * Datos de catálogo que necesita el motor, cargados una vez por turno (armas por clase, matriz de eficacia, zonas).
 * Hay que construirlo dentro de una transacción: las relaciones de las entidades son lazy.
 */
public final class CombatCatalog {

    private final Map<Long, List<ShipClassWeapon>> loadouts = new HashMap<>();
    private final Map<String, Double> multipliers = new HashMap<>();
    private final int[] reachPenalty;
    private final double[] detectionModifier;
    private final Map<Long, double[]> ranges = new HashMap<>();   // weaponId -> eficacia por distancia

    public CombatCatalog(List<ShipClassWeapon> allLoadouts, List<DamageMultiplier> allMultipliers,
                         List<BattleZone> zonesByAxis, List<WeaponRange> weaponRanges) {
        for (ShipClassWeapon slot : allLoadouts) {
            loadouts.computeIfAbsent(slot.getShipClass().getId(), k -> new ArrayList<>()).add(slot);
        }
        for (List<ShipClassWeapon> slots : loadouts.values()) {
            slots.sort(Comparator.comparingInt(ShipClassWeapon::getSlot));
        }
        for (DamageMultiplier m : allMultipliers) {
            multipliers.put(m.getAttackerClass().getId() + ":" + m.getTargetClass().getId(), m.getMultiplier());
        }
        reachPenalty = new int[zonesByAxis.size()];
        detectionModifier = new double[zonesByAxis.size()];
        for (BattleZone z : zonesByAxis) {
            reachPenalty[z.getAxisIndex()] = z.getReachPenalty();
            detectionModifier[z.getAxisIndex()] = z.getDetectionModifier();
        }
        for (WeaponRange r : weaponRanges) {
            if (r.getDistance() < 0) {
                continue;
            }
            double[] row = ranges.computeIfAbsent(r.getWeapon().getId(), k -> new double[0]);
            if (row.length <= r.getDistance()) {
                row = Arrays.copyOf(row, r.getDistance() + 1);
                ranges.put(r.getWeapon().getId(), row);
            }
            row[r.getDistance()] = Math.max(0, r.getEfficiency());
        }
    }

    /**
     * Eficacia del arma a esa distancia efectiva (tabla de alcances). Sin filas en la tabla, 1 hasta rangeZones.
     * 0 = fuera de alcance.
     */
    public double rangeFactor(Weapon w, int distance) {
        if (distance < 0 || w.isService()) {   // la bahía de servicio no dispara
            return 0;
        }
        double[] row = ranges.get(w.getId());
        if (row == null) {
            return distance <= w.getRangeZones() ? 1.0 : 0.0;
        }
        return distance < row.length ? row[distance] : 0.0;
    }

    /** El arma alcanza esa distancia (eficacia mayor que 0). */
    public boolean reaches(Weapon w, int distance) {
        return rangeFactor(w, distance) > 0;
    }

    /** Armas de la clase, ordenadas por ranura (1, 2). */
    public List<ShipClassWeapon> loadout(Long shipClassId) {
        return loadouts.getOrDefault(shipClassId, List.of());
    }

    /** Eficacia de una clase contra otra; sin fila en la matriz vale 1,0. */
    public double multiplier(Long attackerClassId, Long targetClassId) {
        return multipliers.getOrDefault(attackerClassId + ":" + targetClassId, 1.0);
    }

    public int reachPenalty(int zone) {
        return zone >= 0 && zone < reachPenalty.length ? reachPenalty[zone] : 0;
    }

    public double detectionModifier(int zone) {
        return zone >= 0 && zone < detectionModifier.length ? detectionModifier[zone] : 1.0;
    }
}
