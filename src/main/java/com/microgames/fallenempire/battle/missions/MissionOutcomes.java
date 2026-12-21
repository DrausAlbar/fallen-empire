package com.microgames.fallenempire.battle.missions;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import com.microgames.fallenempire.battle.combat.CombatLinks;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.mechanics.gunnery.Volley;
import com.microgames.fallenempire.battle.missions.common.MissionRules;

/**
 * Lo que el combate del tick decide sobre las misiones (solo lo mira; lo aplica el turno después):
 *  - regla común: la misión cancelada con castigo (MissionRules.cancelledPenalized) fracasa si le disparan;
 *  - lo que decide cada misión (Mission.combatOutcome): el reconocimiento fracasa si le disparan, se cancela si lo
 *    detectan y, de vuelta, enciende los postquemadores; el bombardeo en la ida queda detectado;
 *  - la misión que ataca: cumple si dispara su arma de misión contra su objetivo (Mission.strikesWith; struck).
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
            switch (event(s, enemyIntel, wasAttacked)) {
                case FAIL -> failed.add(s.getId());
                case CANCEL -> cancelled.add(s.getId());
                case AFTERBURNERS -> afterburnerReturns.add(s.getId());
                case DETECTED -> detected.add(s.getId());
                case NONE -> { }
            }
        }
        return new MissionOutcomes(failed, afterburnerReturns, cancelled, detected, struckMissionTargets(volleys));
    }

    /** La regla común primero; si no se cumple, lo que decide la misión del grupo. */
    static MissionEvent event(BattleStack s, double enemyIntel, boolean attacked) {
        if (attacked && MissionRules.cancelledPenalized(s)) {
            return MissionEvent.FAIL;
        }
        return MissionRegistry.of(s).combatOutcome(s, enemyIntel, attacked);
    }

    /**
     * Grupos que han disparado su arma de misión contra su objetivo este tick (misión cumplida, aunque lo
     * intercepten): Mission.strikesWith y BattleStack.missionTargetId.
     */
    static List<Long> struckMissionTargets(List<Volley> volleys) {
        Set<Long> struck = new TreeSet<>();
        for (Volley v : volleys) {
            BattleStack s = v.shooter();
            if (MissionRegistry.of(s).strikesWith(s, v.weapon())
                    && v.target().getId().equals(s.getMissionTargetId())) {
                struck.add(s.getId());
            }
        }
        return new ArrayList<>(struck);
    }
}
