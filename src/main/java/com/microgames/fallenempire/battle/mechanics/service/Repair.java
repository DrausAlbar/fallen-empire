package com.microgames.fallenempire.battle.mechanics.service;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.entities.BattleStack;

/** Reparación de casco y escudo por las bahías de servicio. */
final class Repair {

    private Repair() {
    }

    /** Reparte el casco y el escudo: cada uno al de menor porcentaje primero y lo que sobra al siguiente. */
    static Map<Long, double[]> repairAllies(List<BattleStack> allies, double hull, double shield) {
        Map<Long, double[]> given = new LinkedHashMap<>();
        spreadRepair(allies, hull, true, given);
        spreadRepair(allies, shield, false, given);
        return given;
    }

    private static void spreadRepair(List<BattleStack> allies, double amount, boolean hull,
                                     Map<Long, double[]> given) {
        List<BattleStack> damaged = allies.stream()
                .filter(a -> repairMax(a, hull) - repairPool(a, hull) >= 1)
                .sorted(Comparator.comparingDouble((BattleStack a) -> repairPool(a, hull) / repairMax(a, hull))
                        .thenComparing(BattleStack::getId))
                .toList();
        for (BattleStack a : damaged) {
            if (amount <= 0) {
                break;
            }
            double add = Math.min(amount, repairMax(a, hull) - repairPool(a, hull));
            if (hull) {
                a.setHullPool(a.getHullPool() + add);
            } else {
                a.setShieldPool(a.getShieldPool() + add);
            }
            amount -= add;
            given.computeIfAbsent(a.getId(), k -> new double[ServicePhase.SERVICE_FIELDS])[hull ? 0 : 1] += add;
        }
    }

    private static double repairMax(BattleStack s, boolean hull) {
        return (double) s.getShipCount() * (hull ? s.getShipClass().getHull() : s.getShipClass().getShield());
    }

    private static double repairPool(BattleStack s, boolean hull) {
        return hull ? s.getHullPool() : s.getShieldPool();
    }
}
