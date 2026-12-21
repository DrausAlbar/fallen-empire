package com.microgames.fallenempire.battle.objective;

import java.util.List;

import com.microgames.fallenempire.battle.core.ObjectiveRules;
import com.microgames.fallenempire.battle.entities.BattleSide;

/**
 * Pérdida de moral por el objetivo: al cerrar cada ronda, si un bando lo controla, el otro pierde la moral por ronda
 * de la batalla (ObjectiveSettings.moraleLossPerRound).
 */
public final class MoraleDrain {

    private MoraleDrain() {
    }

    /** Aplica la pérdida del tick (si cierra ronda); devuelve el bando que ha perdido moral, o null. */
    public static BattleSide apply(List<BattleSide> sides, int tick, double lossPerRound) {
        if (!ObjectiveRules.closesRound(tick)) {
            return null;
        }
        BattleSide holder = sides.stream().filter(BattleSide::isObjectiveHeld).findFirst().orElse(null);
        if (holder == null) {
            return null;
        }
        BattleSide loser = sides.stream().filter(s -> s != holder).findFirst().orElseThrow();
        Morale.lose(loser, lossPerRound);
        return loser;
    }
}
