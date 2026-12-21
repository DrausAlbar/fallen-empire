package com.microgames.fallenempire.battle.report;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.maneuvers.ManeuverEvent;
import com.microgames.fallenempire.battle.objective.ObjectiveReport;
import com.microgames.fallenempire.battle.report.RoundReport.BattleTotals;
import com.microgames.fallenempire.battle.report.RoundReport.ClassCount;
import com.microgames.fallenempire.battle.report.RoundReport.SideBalance;

/**
 * Balance de un bando: naves destruidas (en unidades, por clase y en valor), grupos aniquilados, naves dañadas y en
 * estado crítico, naves que emprenden la retirada y moral perdida. Del enemigo solo cuenta lo confirmado: sus bajas y
 * su casco con la inteligencia en Evaluando; sus grupos aniquilados, con Contacto; su retirada no se ve.
 */
final class BalanceSection {

    /** Casco (fracción del máximo) por debajo del cual sus naves están en estado crítico. */
    static final double CRITICAL_HULL = 0.5;
    /** Casco por debajo del cual sus naves cuentan como dañadas (por debajo del máximo, con margen de redondeo). */
    static final double DAMAGED_HULL = 0.999;

    /** Maniobras con las que un grupo emprende la retirada. */
    private static final Set<ManeuverEvent.Type> RETREATS = Set.of(ManeuverEvent.Type.RETREAT_STARTED,
            ManeuverEvent.Type.MISSION_FAILED, ManeuverEvent.Type.MISSION_CANCELLED);

    private BalanceSection() {
    }

    /** Balance de un UT del bando propio (ownSide) o del enemigo, visto por viewer. */
    static SideBalance tick(TickInput in, SideRole viewer, boolean ownSide) {
        int destroyed = 0;
        double value = 0;
        int groups = 0;
        int damaged = 0;
        int critical = 0;
        Map<String, double[]> byClass = new TreeMap<>();
        for (ReportStack s : in.stacks().values()) {
            if (ReportIntel.own(s, viewer) != ownSide) {
                continue;
            }
            if (s.destroyed() && ReportIntel.seen(s, viewer)) {
                groups++;
            }
            if (!ReportIntel.statusKnown(s, viewer)) {
                continue;
            }
            int lost = s.shipsLost();
            if (lost > 0) {
                destroyed += lost;
                value += lost * s.shipValue();
                double[] c = byClass.computeIfAbsent(s.className(), k -> new double[2]);
                c[0] += lost;
                c[1] += lost * s.shipValue();
            }
            if (s.shipsAfter() > 0 && s.hullFraction() < DAMAGED_HULL) {
                damaged += s.shipsAfter();
                if (s.hullFraction() < CRITICAL_HULL) {
                    critical += s.shipsAfter();
                }
            }
        }
        List<ClassCount> classes = new ArrayList<>();
        byClass.forEach((cls, c) -> classes.add(new ClassCount(cls, (int) c[0], Math.round(c[1]))));
        int retreated = ownSide ? retreated(in, viewer) : 0;
        long morale = moraleLost(in.combat().objective(), ownSide ? viewer : opponent(viewer));
        return new SideBalance(destroyed, Math.round(value), groups, damaged, critical, retreated, morale, classes);
    }

    /** Naves propias de los grupos que emprenden la retirada en el UT. */
    static int retreated(TickInput in, SideRole viewer) {
        int ships = 0;
        for (ManeuverEvent m : in.maneuvers()) {
            ReportStack s = in.stacks().get(m.stackId());
            if (RETREATS.contains(m.type()) && s != null && ReportIntel.own(s, viewer)) {
                ships += s.shipsAfter();
            }
        }
        return ships;
    }

    static SideRole opponent(SideRole role) {
        return role == SideRole.ATTACKER ? SideRole.DEFENDER : SideRole.ATTACKER;
    }

    /** Moral que pierde un bando en el UT por el control enemigo del objetivo. */
    static long moraleLost(ObjectiveReport o, SideRole role) {
        return o != null && o.moraleLoser() == role ? Math.round(o.moraleLost()) : 0;
    }

    /** Suma un UT al balance de la ronda: lo que se acumula se suma; dañadas y críticas, las del último UT. */
    static SideBalance merge(SideBalance prev, SideBalance next) {
        if (prev == null) {
            return next;
        }
        Map<String, ClassCount> classes = new LinkedHashMap<>();
        for (ClassCount c : prev.byClass()) {
            classes.put(c.className(), c);
        }
        for (ClassCount c : next.byClass()) {
            classes.merge(c.className(), c,
                    (a, b) -> new ClassCount(a.className(), a.ships() + b.ships(), a.value() + b.value()));
        }
        return new SideBalance(prev.shipsDestroyed() + next.shipsDestroyed(),
                prev.valueDestroyed() + next.valueDestroyed(), prev.groupsDestroyed() + next.groupsDestroyed(),
                next.shipsDamaged(), next.shipsCritical(), prev.shipsRetreated() + next.shipsRetreated(),
                prev.moraleLost() + next.moraleLost(), new ArrayList<>(new TreeMap<>(classes).values()));
    }

    /** Pérdidas de la batalla tras el UT. fleetValue: la flota propia que queda (0 en la enemiga). */
    static BattleTotals totals(BattleTotals before, SideBalance tick, long fleetValue) {
        return new BattleTotals(before.shipsDestroyed() + tick.shipsDestroyed(),
                before.valueDestroyed() + tick.valueDestroyed(), fleetValue);
    }

    /** Valor de la flota propia que queda al terminar el UT. */
    static long fleetValue(TickInput in, SideRole viewer) {
        double v = 0;
        for (ReportStack s : in.stacks().values()) {
            if (ReportIntel.own(s, viewer)) {
                v += s.shipsAfter() * s.shipValue();
            }
        }
        return Math.round(v);
    }
}
