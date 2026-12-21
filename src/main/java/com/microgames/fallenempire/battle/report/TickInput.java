package com.microgames.fallenempire.battle.report;

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.microgames.fallenempire.battle.combat.TurnReport;
import com.microgames.fallenempire.battle.maneuvers.ManeuverEvent;
import com.microgames.fallenempire.battle.services.BattleTurnLogData;

/**
 * Todo lo ocurrido en un UT, para redactar el informe de los dos bandos. Puro (sin BD).
 *
 * @param stacks       grupos implicados (los vivos al empezar el UT), por id
 * @param orderNames   código de orden -> nombre
 * @param weaponNames  código de arma -> nombre
 * @param missileCodes armas interceptables (misiles y torpedos)
 */
public record TickInput(int turn, int round, Map<Long, ReportStack> stacks,
                        List<BattleTurnLogData.OrderLine> orders, List<ManeuverEvent> maneuvers, TurnReport combat,
                        Map<String, String> orderNames, Map<String, String> weaponNames, Set<String> missileCodes) {

    public TickInput {
        orders = orders == null ? List.of() : orders;
        maneuvers = maneuvers == null ? List.of() : maneuvers;
        orderNames = orderNames == null ? Map.of() : orderNames;
        weaponNames = weaponNames == null ? Map.of() : weaponNames;
        missileCodes = missileCodes == null ? Set.of() : missileCodes;
    }

    public String weaponName(String code) {
        return weaponNames.getOrDefault(code, code);
    }

    public String orderName(String code) {
        return orderNames.getOrDefault(code, code);
    }
}
