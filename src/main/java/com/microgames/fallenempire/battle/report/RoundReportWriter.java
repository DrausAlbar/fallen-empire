package com.microgames.fallenempire.battle.report;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.mechanics.ammo.Ammo;
import com.microgames.fallenempire.battle.combat.CombatState;
import com.microgames.fallenempire.battle.combat.TurnReport;
import com.microgames.fallenempire.battle.config.ShipValue;
import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.BattleTurnLog;
import com.microgames.fallenempire.battle.entities.BattleVisibility;
import com.microgames.fallenempire.battle.entities.BattleZone;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import com.microgames.fallenempire.battle.entities.SideRole;
import com.microgames.fallenempire.battle.maneuvers.ManeuverEvent;
import com.microgames.fallenempire.battle.objective.ObjectiveTexts;
import com.microgames.fallenempire.battle.repository.BattleTurnLogRepository;
import com.microgames.fallenempire.battle.repository.OrderTypeRepository;
import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.rules.GroupNames;
import com.microgames.fallenempire.util.SimpleJson;

/**
 * Escribe el informe de la ronda (fe_battle_turn_log) al terminar cada tick: suma el tick al informe de su ronda para
 * los dos bandos (RoundReportBuilder) y guarda también los datos en bruto del último tick. Lo que el informe necesita
 * de los grupos y cambia al guardar el combate se toma antes con snapshot.
 */
@Component
public class RoundReportWriter {

    private final BattleTurnLogRepository logs;
    private final OrderTypeRepository orderTypes;

    public RoundReportWriter(BattleTurnLogRepository logs, OrderTypeRepository orderTypes) {
        this.logs = logs;
        this.orderTypes = orderTypes;
    }

    /**
     * Datos de cada grupo para el informe que hay que tomar justo tras el combate (antes de guardarlo y borrar los
     * destruidos): naves antes del combate, lo que sabe de él el enemigo, el indicativo con el que lo ve y la misión
     * que llevaba al empezar el UT.
     */
    public record Snapshot(Map<Long, Integer> shipsBefore, Map<Long, Double> infoSeenByEnemy,
                           Map<Long, String> callsigns, Map<Long, String> missionNames) {
    }

    /**
     * aliases: alias de cada contacto por clave "bando observador:grupo" (turn.CombatPersistence.recordContacts).
     * beforeOrders: los grupos al empezar el UT (su misión antes de las órdenes); liveStacks: tras las órdenes.
     */
    public static Snapshot snapshot(long battleSeed, List<BattleSide> battleSides, List<BattleStack> beforeOrders,
                                    List<BattleStack> liveStacks, Map<Long, Integer> shipsBefore, CombatState state,
                                    Map<String, Integer> aliases) {
        Map<Long, Double> infoSeenByEnemy = new HashMap<>();
        for (BattleVisibility v : state.visibilities()) {
            infoSeenByEnemy.put(v.getTargetStack().getId(), v.getIntel());
        }
        Map<Long, String> callsigns = new HashMap<>();
        for (BattleStack s : liveStacks) {
            long observerSideId = battleSides.stream().filter(sd -> !sd.getId().equals(s.getSide().getId()))
                    .findFirst().map(BattleSide::getId).orElse(0L);
            callsigns.put(s.getId(), GroupNames.enemy(battleSeed, observerSideId, s.getId(),
                    aliases.getOrDefault(observerSideId + ":" + s.getId(), 0)));
        }
        Map<Long, String> missionNames = new HashMap<>();
        for (BattleStack s : beforeOrders) {
            if (s.getMissionOrder() != null) {
                missionNames.put(s.getId(), s.getMissionOrder().getName());
            }
        }
        for (BattleStack s : liveStacks) {
            if (s.getMissionOrder() != null) {
                missionNames.putIfAbsent(s.getId(), s.getMissionOrder().getName());
            }
        }
        return new Snapshot(shipsBefore, infoSeenByEnemy, callsigns, missionNames);
    }

    /**
     * El informe es por ronda: cada tick se suma al de su ronda (turnNumber del registro = número de ronda). En el
     * primer tick de una ronda se parte de lo que dejó la anterior (pérdidas de la batalla y avisos vigentes).
     */
    public void write(Battle battle, int turn, long turnGameSeconds, List<BattleZone> zoneList, Snapshot snapshot,
                      List<BattleStack> liveStacks, List<ShipClassWeapon> allLoadouts,
                      List<BattleTurnLogData.OrderLine> orderLines, List<ManeuverEvent> maneuvers, TurnReport report) {
        BattleTurnLogData data = new BattleTurnLogData(turn, turnGameSeconds, orderLines, maneuvers, report);
        Map<String, String> orderNames = new HashMap<>();
        for (OrderType t : orderTypes.findAll()) {
            orderNames.put(t.getCode(), t.getName());
        }
        Map<String, String> weaponNames = new HashMap<>();
        Set<String> missileCodes = new HashSet<>();
        for (ShipClassWeapon w : allLoadouts) {
            weaponNames.put(w.getWeapon().getCode(), w.getWeapon().getName());
            if (w.getWeapon().isInterceptable()) {
                missileCodes.add(w.getWeapon().getCode());
            }
        }

        int round = BattleRules.roundOfTick(turn);
        TickInput tick = new TickInput(turn, round, reportStacks(liveStacks, snapshot, allLoadouts),
                orderLines, maneuvers, report, orderNames, weaponNames, missileCodes);
        BattleTurnLog row = logs.findByBattleIdAndTurnNumber(battle.getId(), round).orElse(null);
        BattleTurnLog previousRow = row != null ? null
                : logs.findByBattleIdAndTurnNumber(battle.getId(), round - 1).orElse(null);
        if (row == null) {
            row = new BattleTurnLog();
            row.setBattle(battle);
            row.setTurnNumber(round);
        }
        for (SideRole role : SideRole.values()) {
            RoundReport current = RoundReportJson.read(row.summaryFor(role));
            RoundReport previous = previousRow == null ? null : RoundReportJson.read(previousRow.summaryFor(role));
            RoundReport next = RoundReportBuilder.add(current,
                    previous == null ? RoundReport.Carry.EMPTY : previous.carry(), tick, role,
                    ObjectiveTexts.zoneName(battle.getObjective(), zoneList, role));
            if (role == SideRole.ATTACKER) {
                row.setSummaryAttacker(RoundReportJson.write(next));
            } else {
                row.setSummaryDefender(RoundReportJson.write(next));
            }
        }
        row.setGameSeconds(turnGameSeconds);
        row.setSummary(SimpleJson.toJson(data));   // datos en bruto: los del último tick de la ronda
        logs.save(row);
    }

    /**
     * Lo que el informe necesita de cada grupo al terminar el UT (los destruidos siguen en memoria con 0 naves): naves
     * antes y después, lo que sabe de él el enemigo, casco, combustible y armas con la reserva vacía o sin munición.
     */
    static Map<Long, ReportStack> reportStacks(List<BattleStack> liveStacks, Snapshot snapshot,
                                               List<ShipClassWeapon> allLoadouts) {
        Map<Long, List<ShipClassWeapon>> loadoutByClass = new HashMap<>();
        for (ShipClassWeapon w : allLoadouts) {
            loadoutByClass.computeIfAbsent(w.getShipClass().getId(), k -> new ArrayList<>()).add(w);
        }
        Map<Long, ReportStack> result = new HashMap<>();
        for (BattleStack s : liveStacks) {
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
            result.put(s.getId(), new ReportStack(s.getId(), s.getSide().getSideRole(), s.getShipClass().getName(),
                    GroupNames.own(s), snapshot.callsigns().get(s.getId()),
                    snapshot.shipsBefore().getOrDefault(s.getId(), ships), ships,
                    snapshot.infoSeenByEnemy().getOrDefault(s.getId(), 0.0), snapshot.missionNames().get(s.getId()),
                    ShipValue.of(s.getShipClass()), maxHull <= 0 ? 0 : Math.min(1, s.getHullPool() / maxHull),
                    s.getFuel(), reserveEmpty, dry));
        }
        return result;
    }
}
