package com.microgames.fallenempire.battle.mechanics.damage;

import com.microgames.fallenempire.battle.combat.ActiveCombat;
import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.entities.ShipClass;

/** Regeneración del escudo al final del tick. */
public final class ShieldRegeneration {

    private ShieldRegeneration() {
    }

    /** Regeneración del escudo tras el combate, hasta su máximo; no regenera mientras está en combate activo. */
    public static void regenerate(StatResolver stats, BattleStack s, int turn) {
        ShipClass c = s.getShipClass();
        if (c.getShield() <= 0 || c.getShieldRegen() <= 0 || ActiveCombat.inCombat(s, turn)) {
            return;
        }
        double regen = stats.apply(ModifierStat.SHIELD_REGEN, s, c.getShieldRegen()) * s.getShipCount();
        s.setShieldPool(Math.min((double) s.getShipCount() * c.getShield(), s.getShieldPool() + Math.max(0, regen)));
    }
}
