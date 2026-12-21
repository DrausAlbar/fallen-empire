package com.microgames.fallenempire.battle.report;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.report.RoundReport.ReportItem;

/**
 * Avisos de los grupos propios: naves en estado crítico, armas con la reserva de munición vacía, armas sin munición y
 * grupos sin combustible. Un aviso sale en el UT en que aparece (fresh); mientras dura, sigue en los avisos de la
 * ronda (los vigentes). Cada aviso tiene una clave estable (tipo, grupo y arma) para saber si ya estaba.
 */
final class WarningsSection {

    static final String CRITICAL = "critical";
    static final String AMMO = "ammo";
    static final String FUEL = "fuel";

    /** Combustible (%) a partir del cual el grupo se queda sin él. */
    static final double FUEL_EMPTY = 1e-6;

    private WarningsSection() {
    }

    /** Avisos vigentes al terminar el UT, por grupo (en orden de id). */
    static List<ReportItem> current(TickInput in, SideRole viewer) {
        List<ReportItem> items = new ArrayList<>();
        Map<Long, ReportStack> ordered = new TreeMap<>(in.stacks());
        for (ReportStack s : ordered.values()) {
            if (!ReportIntel.own(s, viewer) || s.shipsAfter() <= 0) {
                continue;
            }
            critical(s, items);
            ammo(in, s, items);
            fuel(s, items);
        }
        return items;
    }

    /** Naves en estado crítico: casco del grupo por debajo de BalanceSection.CRITICAL_HULL. */
    static void critical(ReportStack s, List<ReportItem> items) {
        if (s.hullFraction() < BalanceSection.CRITICAL_HULL) {
            items.add(new ReportItem(CRITICAL + ":" + s.id(), CRITICAL,
                    s.name() + ": " + ReportTexts.ships(s.shipsAfter()) + " en estado crítico (casco al "
                            + Math.round(s.hullFraction() * 100) + " %)"));
        }
    }

    /** Armas sin munición (ya no disparan) y armas con la reserva vacía (solo les queda el cargador). */
    static void ammo(TickInput in, ReportStack s, List<ReportItem> items) {
        for (String code : s.dry()) {
            items.add(new ReportItem(AMMO + ":dry:" + s.id() + ":" + code, AMMO,
                    s.name() + ": sin munición de " + in.weaponName(code) + ", ya no dispara"));
        }
        for (String code : s.reserveEmpty()) {
            if (!s.dry().contains(code)) {
                items.add(new ReportItem(AMMO + ":reserve:" + s.id() + ":" + code, AMMO,
                        s.name() + ": reserva de " + in.weaponName(code) + " vacía, solo le queda el cargador"));
            }
        }
    }

    static void fuel(ReportStack s, List<ReportItem> items) {
        if (s.fuel() <= FUEL_EMPTY) {
            items.add(new ReportItem(FUEL + ":" + s.id(), FUEL, s.name() + ": sin combustible"));
        }
    }

    /** Los avisos que aparecen ahora: los vigentes que no estaban en el UT anterior. */
    static List<ReportItem> fresh(List<ReportItem> current, List<ReportItem> previous) {
        Set<String> before = new HashSet<>();
        for (ReportItem w : previous) {
            before.add(w.key());
        }
        return current.stream().filter(w -> !before.contains(w.key())).toList();
    }
}
