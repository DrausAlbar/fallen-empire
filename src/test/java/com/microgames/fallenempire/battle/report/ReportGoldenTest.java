package com.microgames.fallenempire.battle.report;

import static com.microgames.fallenempire.testsupport.GoldenFiles.decimals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.combat.Ammo;
import com.microgames.fallenempire.battle.combat.GoldenBattle;
import com.microgames.fallenempire.battle.config.ShipValue;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.rules.GroupNames;
import com.microgames.fallenempire.testsupport.GoldenFiles;

/**
 * Huella del informe de rondas (reestructuración, paso 0.3): los ticks de GoldenBattle se suman al informe de su ronda
 * para cada bando con RoundReportBuilder, como hace BattleTurnService (cada tick parte del informe de la ronda; el
 * primero de una ronda, de lo que dejó la anterior). Los datos de cada grupo (ReportStack) se preparan como en
 * BattleTurnService.reportStacks.
 *
 * Se vuelca, cada tick y bando, lo que cambia (hechos y avisos nuevos, avisos vigentes y resultado) y, al cerrar cada
 * ronda, el informe entero en el JSON con que se guarda (RoundReportJson). Comprueba también que ese JSON se vuelve a
 * leer igual: si un cambio rompe el formato guardado, los informes viejos de la BD dejarían de leerse.
 *
 * Se compara con src/test/resources/golden/report.txt (GoldenFiles: uso y regeneración).
 */
class ReportGoldenTest {

    /** Nombre de la zona del objetivo que reciben los dos bandos (en la vista sale de BattleViewService). */
    private static final String OBJECTIVE_ZONE = "Tierra de nadie";

    @Test
    void theRoundReportsLeaveTheSameFootprint() {
        GoldenFiles.check("report", new Footprint().run());
    }

    private static final class Footprint {

        private final StringBuilder out = new StringBuilder();
        private final Map<SideRole, RoundReport> current = new HashMap<>();
        private final Map<SideRole, RoundReport> previousRound = new HashMap<>();
        private int round = 0;

        String run() {
            new GoldenBattle().run(this::onTick);
            closeRound();
            return out.toString();
        }

        private void onTick(GoldenBattle.Tick t) {
            int tickRound = BattleRules.roundOfTick(t.turn());
            if (tickRound != round) {
                closeRound();
                round = tickRound;
            }
            TickInput in = new TickInput(t.turn(), tickRound, reportStacks(t), t.orders(), t.maneuvers(), t.report(),
                    orderNames(t), weaponNames(t.loadouts()), missileCodes(t.loadouts()));
            for (SideRole role : SideRole.values()) {
                RoundReport before = current.get(role);
                RoundReport carryFrom = previousRound.get(role);
                RoundReport next = RoundReportBuilder.add(before,
                        carryFrom == null ? RoundReport.Carry.EMPTY : carryFrom.carry(), in, role, OBJECTIVE_ZONE);
                String json = RoundReportJson.write(next);
                assertEquals(next, RoundReportJson.read(json), "el informe guardado se vuelve a leer igual");
                current.put(role, next);
                dumpTick(t.turn(), role, before, next);
            }
        }

        /** Al cerrar una ronda: su informe entero, tal como se guarda, y pasa a ser el "anterior". */
        private void closeRound() {
            for (SideRole role : SideRole.values()) {
                RoundReport r = current.remove(role);
                if (r == null) {
                    continue;
                }
                out.append("== RONDA ").append(r.round()).append(' ').append(role).append(" (guardado)\n")
                        .append(readable(decimals(RoundReportJson.write(r)))).append('\n');
                previousRound.put(role, r);
            }
        }

        private void dumpTick(int turn, SideRole role, RoundReport before, RoundReport next) {
            out.append("T").append(turn).append(' ').append(role);
            List<RoundReport.UtEntry> uts = next.uts();
            int known = before == null ? 0 : before.uts().size();
            for (RoundReport.UtEntry ut : uts.subList(known, uts.size())) {
                out.append("\n  UT ").append(decimals(ut.toString()));
            }
            out.append("\n  avisos ").append(decimals(String.valueOf(next.activeWarnings())));
            if (next.result() != null) {
                out.append("\n  resultado ").append(next.result());
            }
            out.append('\n');
        }

        /** Como BattleTurnService.reportStacks (los destruidos siguen en memoria con 0 naves). */
        private static Map<Long, ReportStack> reportStacks(GoldenBattle.Tick t) {
            Map<Long, List<ShipClassWeapon>> loadoutByClass = new HashMap<>();
            for (ShipClassWeapon w : t.loadouts()) {
                loadoutByClass.computeIfAbsent(w.getShipClass().getId(), k -> new ArrayList<>()).add(w);
            }
            Map<Long, Double> seenByEnemy = new HashMap<>();
            for (BattleVisibility v : t.visibilities()) {
                seenByEnemy.put(v.getTargetStack().getId(), v.getIntel());
            }
            Map<Long, ReportStack> result = new HashMap<>();
            for (BattleStack s : t.stacks()) {
                int ships = Math.max(0, s.getShipCount());
                double maxHull = (double) ships * s.getShipClass().getHull();
                List<String> reserveEmpty = new ArrayList<>();
                List<String> dry = new ArrayList<>();
                for (ShipClassWeapon w : loadoutByClass.getOrDefault(s.getShipClass().getId(), List.of())) {
                    int n = w.getSlot();
                    if (Ammo.dry(s, n)) {
                        dry.add(w.getWeapon().getCode());
                    } else if (w.getWeapon().getAmmoCapacity() > 0 && Ammo.reserve(s, n) >= 0
                            && Ammo.reserve(s, n) <= 1e-9) {
                        reserveEmpty.add(w.getWeapon().getCode());
                    }
                }
                long observerSideId = s.getSide().getSideRole() == SideRole.ATTACKER ? 2L : 1L;
                result.put(s.getId(), new ReportStack(s.getId(), s.getSide().getSideRole(),
                        s.getShipClass().getName(), GroupNames.own(s),
                        GroupNames.enemy(GoldenBattle.SEED, observerSideId, s.getId(), 0),
                        t.shipsBefore().getOrDefault(s.getId(), ships), ships,
                        seenByEnemy.getOrDefault(s.getId(), 0.0), t.missions().get(s.getId()),
                        ShipValue.of(s.getShipClass()), maxHull <= 0 ? 0 : Math.min(1, s.getHullPool() / maxHull),
                        s.getFuel(), reserveEmpty, dry));
            }
            return result;
        }

        private static Map<String, String> orderNames(GoldenBattle.Tick t) {
            Map<String, String> names = new HashMap<>(Map.of("HOLD", "Mantener posición"));
            for (BattleStack s : t.stacks()) {
                if (s.getMissionOrder() != null) {
                    names.put(s.getMissionOrder().getCode(), s.getMissionOrder().getName());
                }
            }
            return names;
        }

        private static Map<String, String> weaponNames(List<ShipClassWeapon> loadouts) {
            Map<String, String> names = new HashMap<>();
            for (ShipClassWeapon w : loadouts) {
                names.put(w.getWeapon().getCode(), w.getWeapon().getName());
            }
            return names;
        }

        private static Set<String> missileCodes(List<ShipClassWeapon> loadouts) {
            Set<String> codes = new HashSet<>();
            for (ShipClassWeapon w : loadouts) {
                if (w.getWeapon().isInterceptable()) {
                    codes.add(w.getWeapon().getCode());
                }
            }
            return codes;
        }

        /** Un objeto del JSON por línea, para que el diff se lea bien. */
        private static String readable(String json) {
            return json.replace("},{", "},\n{").replace("],\"", "],\n\"");
        }
    }
}
