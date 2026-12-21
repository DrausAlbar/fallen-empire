package com.microgames.fallenempire.battle.objective.end;

import com.microgames.fallenempire.battle.combat.CombatCatalog;
import com.microgames.fallenempire.battle.combat.CombatContext;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.entities.BattleEndReason;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.objective.Morale;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Fin de batalla al cerrar el tick: pierde el bando sin naves (ANNIHILATION) o sin moral (MORALE); si caen los dos a la
 * vez, empate. Al llegar a MAX_TICKS decide el casco que queda (TURN_LIMIT).
 */
public final class BattleEnd {

    /** Cómo acaba el tick: sin motivo, la batalla sigue; sin ganador, empate. */
    public record Outcome(BattleEndReason reason, SideRole winner) {
    }

    private BattleEnd() {
    }

    public static Outcome check(CombatContext ctx) {
        CombatState st = ctx.st();
        CombatCatalog cat = ctx.cat();
        BattleEndReason attackerLoss = lossReason(st, cat, st.attacker());
        BattleEndReason defenderLoss = lossReason(st, cat, st.defender());
        if (attackerLoss == null && defenderLoss == null) {
            return st.turn() >= BattleRules.MAX_TICKS ? turnLimitOutcome(st) : new Outcome(null, null);
        }
        if (attackerLoss != null && defenderLoss != null) {
            return new Outcome(attackerLoss, null);                  // empate: los dos caen a la vez
        }
        if (attackerLoss != null) {
            return new Outcome(attackerLoss, SideRole.DEFENDER);
        }
        return new Outcome(defenderLoss, SideRole.ATTACKER);
    }

    /**
     * Límite de turnos: gana el bando que conserve al menos TURN_LIMIT_HULL_RATIO veces el casco total del otro
     * (sumando todas sus naves); si no, empate.
     */
    private static Outcome turnLimitOutcome(CombatState st) {
        double attackerHull = hullOf(st, st.attacker());
        double defenderHull = hullOf(st, st.defender());
        SideRole winner = null;
        if (attackerHull >= BattleRules.TURN_LIMIT_HULL_RATIO * defenderHull) {
            winner = SideRole.ATTACKER;
        } else if (defenderHull >= BattleRules.TURN_LIMIT_HULL_RATIO * attackerHull) {
            winner = SideRole.DEFENDER;
        }
        return new Outcome(BattleEndReason.TURN_LIMIT, winner);
    }

    private static double hullOf(CombatState st, BattleSide side) {
        double hull = 0;
        for (BattleStack s : st.stacksOf(side)) {
            if (s.getShipCount() > 0) {
                hull += s.getHullPool();
            }
        }
        return hull;
    }

    /** Por qué un bando pierde (sin naves o sin moral); null si sigue en pie. */
    private static BattleEndReason lossReason(CombatState st, CombatCatalog cat, BattleSide side) {
        if (shipsOf(st, side) == 0) {
            return BattleEndReason.ANNIHILATION;
        }
        if (Morale.broken(side)) {
            return BattleEndReason.MORALE;
        }
        return null;
    }

    /** Naves que le quedan al bando. */
    public static int shipsOf(CombatState st, BattleSide side) {
        int ships = 0;
        for (BattleStack s : st.stacksOf(side)) {
            ships += s.getShipCount();
        }
        return ships;
    }
}
