package com.microgames.fallenempire.battle.mechanics.service;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.mechanics.ammo.Ammo;
import com.microgames.fallenempire.battle.combat.CombatCatalog;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.Weapon;

/** Reabastecimiento de munición por las bahías de servicio, y la misión con la que un grupo la pide. */
public final class Resupply {

    /** Código de la misión con la que un grupo pide munición: las bahías lo atienden primero. */
    public static final String RESUPPLY_ORDER_CODE = "RESUPPLY";

    private Resupply() {
    }

    /**
     * Reabastece con el presupuesto de las bahías (suministros): primero a los que lo piden con la misión de
     * reabastecimiento, luego al de menor munición en %; a cada uno, primero la munición más cara (los misiles) y con lo
     * que sobra la siguiente arma y el siguiente grupo. Cada munición por nave cuesta Weapon.ammoCost × naves, del
     * presupuesto y de los suministros del bando. Las bahías no llevan munición que reponer.
     */
    static Map<Long, double[]> give(CombatState st, CombatCatalog cat, BattleStack support,
                                                List<BattleStack> allies, double budget) {
        Map<Long, double[]> given = new LinkedHashMap<>();
        BattleSide side = support.getSide();
        List<BattleStack> order = allies.stream()
                .filter(a -> ammoShare(cat, a) < 1 - 1e-9)
                .sorted(Comparator.comparing((BattleStack a) -> !requestsResupply(a))
                        .thenComparingDouble(a -> ammoShare(cat, a))
                        .thenComparing(BattleStack::getId))
                .toList();
        for (BattleStack r : order) {
            List<ShipClassWeapon> slots = cat.loadout(r.getShipClass().getId()).stream()
                    .sorted(Comparator.comparingDouble((ShipClassWeapon x) -> -x.getWeapon().getAmmoCost())
                            .thenComparingInt(ShipClassWeapon::getSlot))
                    .toList();
            double spent = 0;
            for (ShipClassWeapon slot : slots) {
                double available = Math.min(budget, side.getSupplies());
                if (available <= Ammo.EPS) {
                    break;
                }
                Weapon w = slot.getWeapon();
                if (w.isService()) {
                    continue;   // las bahías no gastan munición: no hay nada que reponerles
                }
                int n = slot.getSlot();
                double missing = Ammo.missing(r, n, w);
                double perUnit = Math.max(0, w.getAmmoCost()) * r.getShipCount();
                if (missing <= Ammo.EPS) {
                    continue;
                }
                double add = perUnit > 0 ? Math.min(missing, available / perUnit) : missing;
                double cost = add * perUnit;
                Ammo.refill(r, n, w, add);
                budget -= cost;
                side.setSupplies(Math.max(0, side.getSupplies() - cost));
                spent += cost;
            }
            if (spent > Ammo.EPS) {
                given.computeIfAbsent(r.getId(), k -> new double[ServicePhase.SERVICE_FIELDS])[2] += spent;
            }
            if (Math.min(budget, side.getSupplies()) <= Ammo.EPS) {
                break;
            }
        }
        return given;
    }

    /** El grupo pide munición con la misión de reabastecimiento. */
    public static boolean requestsResupply(BattleStack s) {
        return s.getMissionOrder() != null && RESUPPLY_ORDER_CODE.equals(s.getMissionOrder().getCode());
    }

    /** Munición que le queda (cargador y reserva de sus armas, sin las bahías) respecto a la que lleva llena, de 0 a 1. */
    public static double ammoShare(CombatCatalog cat, BattleStack s) {
        double have = 0;
        double full = 0;
        for (ShipClassWeapon slot : cat.loadout(s.getShipClass().getId())) {
            Weapon w = slot.getWeapon();
            if (w.isService()) {
                continue;   // las bahías no cuentan: no gastan munición
            }
            double magazine = Ammo.magazine(s, slot.getSlot());
            double reserve = Ammo.reserve(s, slot.getSlot());
            double capacity = Math.max(1, w.getMagazineSize()) + Math.max(0, w.getAmmoCapacity());
            have += magazine < 0 || reserve < 0 ? capacity : magazine + reserve;
            full += capacity;
        }
        return full <= 0 ? 1 : have / full;
    }
}
