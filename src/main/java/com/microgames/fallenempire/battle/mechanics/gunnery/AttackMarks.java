package com.microgames.fallenempire.battle.mechanics.gunnery;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Grupos a los que han disparado este tick: se les marca el tick (BattleStack.lastAttackedTurn). */
public final class AttackMarks {

    private AttackMarks() {
    }

    /** Marca a cada blanco de las andanadas y devuelve sus ids. */
    public static Set<Long> mark(List<Volley> volleys, int turn) {
        Set<Long> attacked = new HashSet<>();
        for (Volley v : volleys) {
            attacked.add(v.target().getId());
            v.target().setLastAttackedTurn(turn);
        }
        return attacked;
    }
}
