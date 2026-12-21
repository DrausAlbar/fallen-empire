package com.microgames.fallenempire.battle.view;

import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.battle.combat.IntelLevel;
import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.rules.BattleRules;

/** Indicadores de la cabecera: naves propias, grupos enemigos detectados y, al terminar, el resultado y su motivo. */
public record Indicators(int ownShips, int detectedGroups, int undetected, String resultLabel, String endReasonLabel) {

    public static Indicators of(ViewScene sc) {
        List<BattleStack> ownStacks = sc.ownStacks();
        List<BattleStack> enemyStacks = sc.enemyStacks();
        Map<Long, Double> infoByStack = sc.infoByStack();
        Battle battle = sc.battle();
        BattleSide ownSide = sc.ownSide();
        boolean spectator = sc.spectator();
        boolean active = sc.active();
        int ownShips = ownStacks.stream().mapToInt(BattleStack::getShipCount).sum();
        int detectedGroups = 0;
        int undetected = 0;
        for (BattleStack e : enemyStacks) {
            if (IntelLevel.reached(infoByStack.getOrDefault(e.getId(), 0.0), IntelLevel.ANALYZING)) {
                detectedGroups++;
            } else if (!infoByStack.containsKey(e.getId())) {
                undetected++;   // todavía sin calcular (antes del primer turno)
            }
        }

        String resultLabel = null;
        String endReasonLabel = null;
        if (!active) {
            if (battle.getWinnerRole() == null) {
                resultLabel = "Empate";
            } else if (spectator) {
                resultLabel = battle.getWinnerRole() == SideRole.ATTACKER ? "Gana el atacante" : "Gana el defensor";
            } else {
                resultLabel = battle.getWinnerRole() == ownSide.getSideRole() ? "Victoria" : "Derrota";
            }
            endReasonLabel = battle.getEndReason() == null ? null : switch (battle.getEndReason()) {
                case GOAL_ACHIEVED -> "Objetivo cumplido";
                case MORALE -> "Moral agotada";
                case ANNIHILATION -> "Aniquilación";
                case TURN_LIMIT -> "Límite de " + BattleRules.MAX_ROUNDS + " rondas";
                case SUPPLIES -> "Sin suministros";
            };
        }
        return new Indicators(ownShips, detectedGroups, undetected, resultLabel, endReasonLabel);
    }
}
