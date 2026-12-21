package com.microgames.fallenempire.battle.mechanics.ammo;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.battle.combat.Ammo;
import com.microgames.fallenempire.battle.combat.CombatCatalog;
import com.microgames.fallenempire.battle.combat.CombatContext;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.combat.TurnReport;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;

/** Munición en el tick: se cuenta la de los grupos nuevos al empezar y se recargan los cargadores al terminar. */
public final class AmmoPhase {

    private AmmoPhase() {
    }

    /** Grupos que aún no tienen la munición contada (nuevos): cargador lleno y reserva completa. */
    public static void init(CombatContext ctx) {
        CombatState st = ctx.st();
        CombatCatalog cat = ctx.cat();
        for (BattleStack s : st.allStacks()) {
            for (ShipClassWeapon slot : cat.loadout(s.getShipClass().getId())) {
                Ammo.init(s, slot.getSlot(), slot.getWeapon());
            }
        }
    }

    /**
     * Al final del turno, los cargadores vacíos se llenan desde la reserva y el arma recarga (Weapon.cooldownTurns).
     * Devuelve las armas sin munición (ni cargador ni reserva), para avisar al jugador.
     */
    public static List<TurnReport.AmmoWarning> reload(CombatContext ctx) {
        CombatState st = ctx.st();
        CombatCatalog cat = ctx.cat();
        List<TurnReport.AmmoWarning> dry = new ArrayList<>();
        for (BattleStack s : st.allStacks()) {
            if (s.getShipCount() <= 0) {
                continue;
            }
            for (ShipClassWeapon slot : cat.loadout(s.getShipClass().getId())) {
                int n = slot.getSlot();
                s.setReadyAt(n, Ammo.reload(s, n, slot.getWeapon(), st.turn(), s.readyAt(n)));
                if (Ammo.dry(s, n)) {
                    dry.add(new TurnReport.AmmoWarning(s.getId(), slot.getWeapon().getCode()));
                }
            }
        }
        return dry;
    }
}
