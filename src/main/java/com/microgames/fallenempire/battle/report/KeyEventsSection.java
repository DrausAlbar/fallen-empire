package com.microgames.fallenempire.battle.report;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.microgames.fallenempire.battle.combat.TurnReport;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.maneuvers.ManeuverEvent;
import com.microgames.fallenempire.battle.objective.ObjectiveReport;
import com.microgames.fallenempire.battle.report.RoundReport.BattleTotals;
import com.microgames.fallenempire.battle.report.RoundReport.MissionLine;
import com.microgames.fallenempire.battle.report.RoundReport.ReportItem;
import com.microgames.fallenempire.battle.report.RoundReport.SideBalance;

/**
 * Hechos clave de un UT, en este orden: primera baja de cada bando, grupos aniquilados, retiradas, misiones que se
 * cumplen, fallan o se cancelan, toma del objetivo y final de la batalla. Solo lo que sabe quien lee.
 */
final class KeyEventsSection {

    static final String LOSS = "loss";
    static final String KILL = "kill";
    static final String RETREAT = "retreat";
    static final String OBJECTIVE = "objective";
    static final String END = "end";

    /** Cómo se nombra la zona del objetivo si no se sabe su nombre. */
    static final String DEFAULT_OBJECTIVE_ZONE = "la zona del objetivo";

    private KeyEventsSection() {
    }

    static List<ReportItem> facts(TickInput in, SideRole viewer, RoundReport.Carry before, SideBalance own,
                                  SideBalance enemy, List<MissionLine> missions, String objectiveZone) {
        List<ReportItem> facts = new ArrayList<>();
        firstLosses(before.own(), own, before.enemy(), enemy, facts);
        annihilated(in, viewer, facts);
        retreats(in, viewer, facts);
        for (MissionLine m : missions) {
            facts.add(item(m.kind(), "Misión " + m.outcome().toLowerCase() + ": " + m.group() + " (" + m.mission()
                    + "). " + m.reason() + "."));
        }
        objective(viewer, in.combat().objective(), objectiveZone, facts);
        end(in.combat(), viewer, facts);
        return facts;
    }

    /** La primera baja de la batalla de cada bando (del enemigo, la primera confirmada). */
    static void firstLosses(BattleTotals ownBefore, SideBalance own, BattleTotals enemyBefore, SideBalance enemy,
                            List<ReportItem> facts) {
        if (ownBefore.shipsDestroyed() == 0 && own.shipsDestroyed() > 0) {
            facts.add(item(LOSS, "Primera baja: pierdes " + ReportTexts.ships(own.shipsDestroyed()) + "."));
        }
        if (enemyBefore.shipsDestroyed() == 0 && enemy.shipsDestroyed() > 0) {
            facts.add(item(KILL, "Primera baja enemiga confirmada: " + ReportTexts.ships(enemy.shipsDestroyed())
                    + " destruidas."));
        }
    }

    /** Grupos aniquilados: los propios siempre; los enemigos, si se les veía. */
    static void annihilated(TickInput in, SideRole viewer, List<ReportItem> facts) {
        Map<Long, ReportStack> ordered = new TreeMap<>(in.stacks());
        for (ReportStack s : ordered.values()) {
            if (!s.destroyed() || !ReportIntel.seen(s, viewer)) {
                continue;
            }
            String name = ReportTexts.withClass(ReportIntel.label(s, viewer), ReportIntel.knownClass(s, viewer));
            facts.add(ReportIntel.own(s, viewer)
                    ? item(LOSS, "Tu grupo " + name + " ha sido aniquilado.")
                    : item(KILL, "Grupo enemigo " + name + " aniquilado."));
        }
    }

    /** Grupos propios que se repliegan por orden (las misiones fracasadas o canceladas van con las misiones). */
    static void retreats(TickInput in, SideRole viewer, List<ReportItem> facts) {
        for (ManeuverEvent m : in.maneuvers()) {
            ReportStack s = in.stacks().get(m.stackId());
            if (m.type() == ManeuverEvent.Type.RETREAT_STARTED && s != null && ReportIntel.own(s, viewer)) {
                facts.add(item(RETREAT, s.name() + " se repliega con " + ReportTexts.ships(s.shipsAfter()) + "."));
            }
        }
    }

    /** Quién toma el control del objetivo (la moral que se pierde va al balance). */
    static void objective(SideRole viewer, ObjectiveReport o, String zoneName, List<ReportItem> facts) {
        if (o == null || o.capturedBy() == null) {
            return;
        }
        String zone = zoneName != null ? zoneName : DEFAULT_OBJECTIVE_ZONE;
        facts.add(item(OBJECTIVE, o.capturedBy() == viewer ? "Tomas el control de " + zone + "."
                : "El enemigo toma el control de " + zone + "."));
    }

    static void end(TurnReport combat, SideRole viewer, List<ReportItem> facts) {
        if (combat.endReason() != null) {
            facts.add(item(END, ReportTexts.result(combat.endReason(), combat.winner(), viewer)));
        }
    }

    private static ReportItem item(String kind, String text) {
        return new ReportItem(null, kind, text);
    }
}
