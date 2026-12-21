package com.microgames.fallenempire.battle.report;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.microgames.fallenempire.battle.combat.TurnReport;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.report.RoundReport.FireLine;
import com.microgames.fallenempire.battle.report.RoundReport.GroupCombat;
import com.microgames.fallenempire.battle.report.RoundReport.MissileCount;

/**
 * Combate de cada grupo propio, agrupado para que no crezca con los disparos: una línea por grupo contrario y arma,
 * con disparos, impactos y a dónde fue el daño (escudo, blindaje y casco); y los misiles lanzados y recibidos, con lo
 * que derribaron los antiaéreos y lo que desviaron las bengalas. El grupo contrario, como lo conoce quien lee.
 */
final class CombatSection {

    private CombatSection() {
    }

    /** Combate de los grupos propios en un UT (los que dispararon, recibieron fuego o perdieron naves). */
    static List<GroupCombat> tick(TickInput in, SideRole viewer) {
        Map<Long, Acc> groups = new TreeMap<>();
        for (TurnReport.VolleyReport v : in.combat().volleys()) {
            ReportStack shooter = in.stacks().get(v.shooterStackId());
            ReportStack target = in.stacks().get(v.targetStackId());
            if (shooter == null || target == null) {
                continue;
            }
            boolean missile = in.missileCodes().contains(v.weaponCode());
            String weapon = in.weaponName(v.weaponCode());
            if (ReportIntel.own(shooter, viewer)) {
                Acc a = groups.computeIfAbsent(shooter.id(), k -> new Acc(shooter));
                a.fired.add(line(ReportIntel.label(target, viewer), ReportIntel.knownClass(target, viewer), weapon, v));
                if (missile) {
                    a.missilesOut = a.missilesOut.plus(missiles(v));
                }
            }
            if (ReportIntel.own(target, viewer)) {
                Acc a = groups.computeIfAbsent(target.id(), k -> new Acc(target));
                a.received.add(line(ReportIntel.label(shooter, viewer), ReportIntel.knownClass(shooter, viewer),
                        weapon, v));
                if (missile) {
                    a.missilesIn = a.missilesIn.plus(missiles(v));
                }
            }
        }
        for (ReportStack s : in.stacks().values()) {
            if (ReportIntel.own(s, viewer) && s.shipsLost() > 0) {
                groups.computeIfAbsent(s.id(), k -> new Acc(s));
            }
        }
        return groups.values().stream().map(Acc::build).toList();
    }

    static FireLine line(String other, String otherClass, String weapon, TurnReport.VolleyReport v) {
        return new FireLine(other, otherClass, weapon, v.shots(), Math.round(v.hits()), Math.round(v.shieldDamage()),
                Math.round(v.armorStopped()), Math.round(v.hullDamage()));
    }

    static MissileCount missiles(TurnReport.VolleyReport v) {
        return new MissileCount(v.shots(), v.shotDown(), v.flared(), Math.round(v.hits()));
    }

    /** Suma un UT al combate de la ronda: grupos por nombre; sus líneas, por grupo contrario y arma. */
    static List<GroupCombat> merge(List<GroupCombat> prev, List<GroupCombat> next) {
        Map<String, GroupCombat> groups = new LinkedHashMap<>();
        for (GroupCombat g : prev == null ? List.<GroupCombat>of() : prev) {
            groups.put(g.name(), g);
        }
        for (GroupCombat g : next) {
            GroupCombat old = groups.get(g.name());
            groups.put(g.name(), old == null ? g : new GroupCombat(g.name(), g.className(),
                    old.shipsLost() + g.shipsLost(), old.destroyed() || g.destroyed(),
                    mergeLines(old.fired(), g.fired()), mergeLines(old.received(), g.received()),
                    old.missilesOut().plus(g.missilesOut()), old.missilesIn().plus(g.missilesIn())));
        }
        return new ArrayList<>(groups.values());
    }

    /** Líneas sumadas por grupo contrario y arma; la clase, la última conocida. */
    static List<FireLine> mergeLines(List<FireLine> a, List<FireLine> b) {
        Map<String, FireLine> lines = new LinkedHashMap<>();
        for (List<FireLine> list : List.of(a, b)) {
            for (FireLine l : list) {
                lines.merge(l.other() + "\u0000" + l.weapon(), l, (o, n) -> new FireLine(n.other(),
                        n.otherClass() != null ? n.otherClass() : o.otherClass(), n.weapon(), o.shots() + n.shots(),
                        o.hits() + n.hits(), o.shield() + n.shield(), o.armor() + n.armor(), o.hull() + n.hull()));
            }
        }
        return new ArrayList<>(lines.values());
    }

    /** Lo que se va juntando de un grupo propio en el UT. */
    private static final class Acc {
        private final ReportStack stack;
        private final List<FireLine> fired = new ArrayList<>();
        private final List<FireLine> received = new ArrayList<>();
        private MissileCount missilesOut = MissileCount.EMPTY;
        private MissileCount missilesIn = MissileCount.EMPTY;

        private Acc(ReportStack stack) {
            this.stack = stack;
        }

        private GroupCombat build() {
            return new GroupCombat(stack.name(), stack.className(), stack.shipsLost(), stack.destroyed(),
                    mergeLines(fired, List.of()), mergeLines(received, List.of()), missilesOut, missilesIn);
        }
    }
}
