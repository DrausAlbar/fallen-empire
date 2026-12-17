package com.microgames.fallenempire.battle.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.DamageMultiplier;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;

/**
 * Datos de catálogo que necesita el motor, cargados una vez por turno (armas por clase, matriz de eficacia, zonas).
 * Hay que construirlo dentro de una transacción: las relaciones de las entidades son lazy.
 */
public final class CombatCatalog {

    private final Map<Long, List<ShipClassWeapon>> loadouts = new HashMap<>();
    private final Map<String, Double> multipliers = new HashMap<>();
    private final int[] reachPenalty;
    private final double[] detectionModifier;

    public CombatCatalog(List<ShipClassWeapon> allLoadouts, List<DamageMultiplier> allMultipliers,
                         List<BattleZone> zonesByAxis) {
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
    }

    /** El arma alcanza esa distancia efectiva: hasta su alcance máximo. La bahía de servicio no dispara. */
    public boolean reaches(Weapon w, int distance) {
        return distance >= 0 && !w.isService() && distance <= w.getRangeZones();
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
