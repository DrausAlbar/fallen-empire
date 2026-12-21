package com.microgames.fallenempire.battle.combat;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.mechanics.gunnery.Volley;
import com.microgames.fallenempire.battle.missions.MissionOutcomes;
import com.microgames.fallenempire.battle.objective.ObjectiveReport;
import com.microgames.fallenempire.battle.objective.end.BattleEnd;

/** Junta lo que han dado las fases del combate en el TurnReport del tick. Solo lee. */
final class TurnReportAssembler {

    private TurnReportAssembler() {
    }

    /** dealt: por andanada, daño al escudo, al casco, casco a través del escudo y lo que paró el blindaje. */
    static TurnReport assemble(CombatState st, List<Volley> volleys, List<double[]> dealt,
                               List<TurnReport.StackLoss> losses, List<TurnReport.RepairReport> repairs,
                               List<TurnReport.AmmoWarning> outOfAmmo, ObjectiveReport objective,
                               BattleEnd.Outcome outcome, MissionOutcomes missions) {
        return new TurnReport(st.turn(), volleyReports(volleys, dealt), losses, destroyedIds(st), missions.failed(),
                repairs, sideStatuses(st), outcome.reason(), outcome.winner(), outOfAmmo,
                missions.afterburnerReturns(), objective, missions.cancelled(), missions.detected(), missions.struck());
    }

    private static List<TurnReport.VolleyReport> volleyReports(List<Volley> volleys, List<double[]> dealt) {
        List<TurnReport.VolleyReport> volleyReports = new ArrayList<>();
        for (int i = 0; i < volleys.size(); i++) {
            Volley v = volleys.get(i);
            double[] d = dealt.get(i);
            volleyReports.add(new TurnReport.VolleyReport(v.shooter().getId(), v.target().getId(),
                    v.weapon().getCode(), v.shots(), v.intercepted(), v.hits(), v.rawDamage(), d[0], d[1], d[2],
                    d[3], v.flared()));
        }
        return volleyReports;
    }

    private static List<Long> destroyedIds(CombatState st) {
        List<Long> destroyedIds = new ArrayList<>();
        for (BattleStack d : st.destroyedStacks()) {
            destroyedIds.add(d.getId());
        }
        return destroyedIds;
    }

    private static List<TurnReport.SideStatus> sideStatuses(CombatState st) {
        List<TurnReport.SideStatus> statuses = new ArrayList<>();
        for (BattleSide side : List.of(st.attacker(), st.defender())) {
            statuses.add(new TurnReport.SideStatus(side.getSideRole(), side.getSupplies(),
                    side.getCommandPoints(), BattleEnd.shipsOf(st, side)));
        }
        return statuses;
    }
}
