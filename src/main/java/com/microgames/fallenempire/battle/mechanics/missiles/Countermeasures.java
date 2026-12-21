package com.microgames.fallenempire.battle.mechanics.missiles;

import com.microgames.fallenempire.battle.entities.ShipClassWeapon;

import java.util.List;
import com.microgames.fallenempire.battle.combat.CombatFormulas;

/**
 * Contramedidas (bengalas): la única defensa propia de un grupo contra los misiles lanzados contra él. Sustituyen a la
 * antigua defensa antimisil de la clase; de defender a los demás se encargan los antiaéreos.
 */
public final class Countermeasures {

    private Countermeasures() {
    }

    /** Ranura de las bengalas de un armamento (la primera contramedida), o null. */
    public static ShipClassWeapon slotOf(List<ShipClassWeapon> loadout) {
        for (ShipClassWeapon l : loadout) {
            if (l.getWeapon().isCountermeasure()) {
                return l;
            }
        }
        return null;
    }

    /** Probabilidad base de desviar un misil (sin distancia ni velocidad del misil): la de sus bengalas, o 0. */
    public static double baseChance(List<ShipClassWeapon> loadout) {
        ShipClassWeapon l = slotOf(loadout);
        return l == null ? 0 : CombatFormulas.clamp(l.getWeapon().getSelfDefense(), 0, 1);
    }
}
