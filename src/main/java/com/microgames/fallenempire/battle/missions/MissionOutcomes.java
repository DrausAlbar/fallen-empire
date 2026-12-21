package com.microgames.fallenempire.battle.missions;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import com.microgames.fallenempire.battle.combat.CombatLinks;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.missions.bombing.Bombing;
import com.microgames.fallenempire.battle.missions.reconnaissance.Reconnaissance;
import com.microgames.fallenempire.battle.mechanics.gunnery.Volley;

/**
 * Lo que el combate del tick decide sobre las misiones (solo lo mira; lo aplica el turno después):
 *  - reconocimiento y misión cancelada (Reconnaissance.outcome): fracasa si le disparan, se cancela si lo detectan y,
 *    de vuelta, enciende los postquemadores;
 *  - bombardeo en la ida (Bombing.outcome): detectado si el enemigo lo ve o le disparan;
 *  - bombardeo que ataca: cumple si lanza su arma de misión contra su objetivo (struck).
 */
public record MissionOutcomes(List<Long> failed, List<Long> afterburnerReturns, List<Long> cancelled,
                              List<Long> detected, List<Long> struck) {

    public static MissionOutcomes evaluate(CombatState st, CombatLinks links, Set<Long> attacked,
                                           List<Volley> volleys) {
        List<Long> failed = new ArrayList<>();
        List<Long> afterburnerReturns = new ArrayList<>();
        List<Long> cancelled = new ArrayList<>();
        List<Long> detected = new ArrayList<>();
        for (BattleStack s : st.allStacks()) {
            double enemyIntel = links.intel(st.enemyOf(s.getSide()), s);
            boolean wasAttacked = attacked.contains(s.getId());
            // Reconocimiento y misión cancelada: fracasa si le dispararon, se cancela si lo detectan (Reconnaissance).
            switch (Reconnaissance.outcome(s, enemyIntel, wasAttacked)) {
                case FAIL -> failed.add(s.getId());
                case CANCEL -> cancelled.add(s.getId());
                case AFTERBURNERS -> afterburnerReturns.add(s.getId());
                default -> { }
            }
            // Bombardeo en la ida: detectado si el enemigo lo ve o le disparan (Bombing).
            if (Bombing.outcome(s, enemyIntel, wasAttacked) == Bombing.Outcome.DETECTED) {
                detected.add(s.getId());
            }
        }
        return new MissionOutcomes(failed, afterburnerReturns, cancelled, detected, struckMissionTargets(volleys));
    }

    /**
     * Bombarderos que han lanzado su arma de misión (el torpedo) contra su objetivo este tick (misión cumplida, aunque
     * lo intercepten): Bombing.striking, Bombing.isStrikeWeapon y BattleStack.missionTargetId.
     */
    static List<Long> struckMissionTargets(List<Volley> volleys) {
        Set<Long> struck = new TreeSet<>();
        for (Volley v : volleys) {
            BattleStack s = v.shooter();
            if (Bombing.striking(s) && Bombing.isStrikeWeapon(v.weapon())
                    && v.target().getId().equals(s.getMissionTargetId())) {
                struck.add(s.getId());
            }
        }
        return new ArrayList<>(struck);
    }
}
