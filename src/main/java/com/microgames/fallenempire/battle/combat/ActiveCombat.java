package com.microgames.fallenempire.battle.combat;

import com.microgames.fallenempire.battle.entities.BattleStack;

/**
 * Combate activo: un grupo que dispara o recibe disparos (también misiles derribados, y el antiaéreo que intercepta)
 * está en combate durante ACTIVE_COMBAT_TICKS ticks. Mientras dura, no recibe munición ni reparaciones.
 */
public final class ActiveCombat {

    /** Ticks que dura el combate activo desde el último disparo hecho o recibido (PROVISIONAL). */
    public static final int ACTIVE_COMBAT_TICKS = 10;

    private ActiveCombat() {
    }

    /** El grupo ha disparado o le han disparado en este tick. */
    public static void mark(BattleStack s, int turn) {
        s.setLastCombatTurn(turn);
    }

    /** Sigue en combate activo en este tick (el tick del disparo cuenta como el primero). */
    public static boolean inCombat(BattleStack s, int turn) {
        Integer last = s.getLastCombatTurn();
        return last != null && turn - last < ACTIVE_COMBAT_TICKS;
    }
}
