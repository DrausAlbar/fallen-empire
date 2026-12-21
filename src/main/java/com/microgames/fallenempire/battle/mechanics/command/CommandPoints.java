package com.microgames.fallenempire.battle.mechanics.command;

import com.microgames.fallenempire.battle.combat.CombatFormulas;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.entities.BattleSide;

/** Puntos de mando: cada bando gana COMMAND_POINTS_PER_ROUND al cerrar cada ronda de estrategia. */
public final class CommandPoints {

    private CommandPoints() {
    }

    /** Si este tick cierra una ronda de estrategia, el bando gana sus puntos de mando. */
    public static void roundIncome(CombatState st, BattleSide side) {
        if (st.turn() > 0 && st.strategyEveryTurns() > 0 && st.turn() % st.strategyEveryTurns() == 0) {
            side.setCommandPoints(side.getCommandPoints() + CombatFormulas.COMMAND_POINTS_PER_ROUND);
        }
    }
}
