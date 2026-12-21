package com.microgames.fallenempire.battle.report;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.report.RoundReport.BattleTotals;
import com.microgames.fallenempire.battle.report.RoundReport.Carry;
import com.microgames.fallenempire.battle.report.RoundReport.GroupCombat;
import com.microgames.fallenempire.battle.report.RoundReport.MissionLine;
import com.microgames.fallenempire.battle.report.RoundReport.ReportItem;
import com.microgames.fallenempire.battle.report.RoundReport.SideBalance;
import com.microgames.fallenempire.battle.report.RoundReport.UtEntry;

/**
 * Junta las piezas del informe: suma un UT al informe de su ronda para un bando. Puro (sin BD).
 * Cada pieza en su sección: BalanceSection (pérdidas), KeyEventsSection (hechos clave), WarningsSection (avisos),
 * CombatSection (combate por grupo) y MissionsSection (misiones y órdenes). Los avisos nunca se mezclan con los
 * hechos: cada UT guarda los dos por separado.
 */
public final class RoundReportBuilder {

    private RoundReportBuilder() {
    }

    /**
     * @param current       informe de la ronda hasta el UT anterior (null si es su primer UT)
     * @param previous      lo que deja la ronda anterior (pérdidas de la batalla y avisos vigentes); se usa solo si
     *                      current es null. Carry.EMPTY en la primera ronda.
     * @param objectiveZone nombre de la zona del objetivo para este bando (null si no hay)
     */
    public static RoundReport add(RoundReport current, Carry previous, TickInput in, SideRole viewer,
                                  String objectiveZone) {
        Carry before = current != null ? current.carry() : (previous != null ? previous : Carry.EMPTY);

        SideBalance own = BalanceSection.tick(in, viewer, true);
        SideBalance enemy = BalanceSection.tick(in, viewer, false);
        BattleTotals ownTotals = BalanceSection.totals(before.own(), own, BalanceSection.fleetValue(in, viewer));
        BattleTotals enemyTotals = BalanceSection.totals(before.enemy(), enemy, 0);

        List<MissionLine> missions = MissionsSection.missions(in, viewer);
        List<ReportItem> facts = KeyEventsSection.facts(in, viewer, before, own, enemy, missions, objectiveZone);
        List<ReportItem> warnings = WarningsSection.current(in, viewer);
        List<ReportItem> fresh = WarningsSection.fresh(warnings, before.activeWarnings());
        List<GroupCombat> combat = CombatSection.tick(in, viewer);

        List<UtEntry> uts = new ArrayList<>(current == null ? List.of() : current.uts());
        if (!facts.isEmpty() || !fresh.isEmpty()) {
            uts.add(new UtEntry(in.turn(), facts, fresh));
        }
        String result = in.combat().endReason() != null
                ? ReportTexts.result(in.combat().endReason(), in.combat().winner(), viewer)
                : current != null ? current.result() : null;
        return new RoundReport(in.round(), in.turn(),
                BalanceSection.merge(current == null ? null : current.own(), own),
                BalanceSection.merge(current == null ? null : current.enemy(), enemy),
                ownTotals, enemyTotals, uts, warnings,
                CombatSection.merge(current == null ? null : current.combat(), combat),
                concat(current == null ? null : current.missions(), missions),
                concat(current == null ? null : current.orders(), MissionsSection.orders(in, viewer)),
                result);
    }

    private static <T> List<T> concat(List<T> a, List<T> b) {
        List<T> all = new ArrayList<>(a == null ? List.of() : a);
        all.addAll(b);
        return all;
    }
}
