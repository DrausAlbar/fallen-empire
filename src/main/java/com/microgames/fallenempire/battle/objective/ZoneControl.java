package com.microgames.fallenempire.battle.objective;

import com.microgames.fallenempire.battle.combat.CombatEngine;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.maneuvers.Reconnaissance;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;

/**
 * Quién manda en una zona: la suma de la firma de serie (CombatEngine.baseGroupSignature: firma de la clase × factor
 * del número de naves, sin modificadores, marcha ni emisión) de los grupos de cada bando que están parados en ella.
 * Puro: solo lee el estado del turno.
 */
public final class ZoneControl {

    private ZoneControl() {
    }

    /**
     * El grupo cuenta para el control de la zona: con naves, en ella, sin viajar (los que van de paso no cuentan) y
     * no escondido en una misión encubierta (quien se oculta no ocupa la zona).
     */
    public static boolean holds(CombatState st, BattleStack s, int zone) {
        return s.getShipCount() > 0
                && !StackManeuvers.traveling(s)
                && !CombatEngine.onCovertMission(s)
                && !Reconnaissance.controlsLocked(s)
                && st.zoneOf(s) == zone;
    }

    /** Firma de serie que el bando tiene parada en la zona. */
    public static double signature(CombatState st, BattleSide side, int zone) {
        double total = 0;
        for (BattleStack s : st.stacksOf(side)) {
            if (holds(st, s, zone)) {
                total += CombatEngine.baseGroupSignature(s);
            }
        }
        return total;
    }

    /** Quién va por delante: el de más firma; nadie si ninguno tiene o empatan. */
    public static SideRole leader(double attackerSignature, double defenderSignature) {
        if (attackerSignature > defenderSignature) {
            return SideRole.ATTACKER;
        }
        if (defenderSignature > attackerSignature) {
            return SideRole.DEFENDER;
        }
        return null;
    }
}
