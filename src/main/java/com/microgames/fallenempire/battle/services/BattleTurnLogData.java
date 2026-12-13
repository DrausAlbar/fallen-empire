package com.microgames.fallenempire.battle.services;

import java.util.List;

import com.microgames.fallenempire.battle.combat.TurnReport;
import com.microgames.fallenempire.battle.maneuvers.ManeuverEvent;

/** Contenido del informe de un turno (se guarda como JSON en BattleTurnLog.summary). */
public record BattleTurnLogData(
        int turn,
        long gameSeconds,
        List<OrderLine> orders,
        List<ManeuverEvent> maneuvers,
        TurnReport combat) {

    /**
     * Orden efectiva de un grupo. order = "CONTINUE" si seguía con su misión.
     * rejected = por qué no valió la orden pedida (null si valió o no se pidió ninguna).
     */
    public record OrderLine(Long stackId, String order, int percent, String source, String rejected,
                            Long targetStackId) {
    }
}
