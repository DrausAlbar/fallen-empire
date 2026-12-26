package com.microgames.fallenempire.colony;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.microgames.fallenempire.colony.catalog.ReserveKind;
import com.microgames.fallenempire.colony.rules.ReserveGoal;
import com.microgames.fallenempire.colony.rules.Warehouse;
import com.microgames.fallenempire.game.rules.ImperialCalendar;

/**
 * Cuánto se guarda en cada reserva de infraestructura antes que en el almacén: el objetivo del jugador
 * ({@link ReserveGoal}) en unidades, según lo que gasta la población que comparte el almacén. Puro.
 */
public final class ReserveNeeds {

    private ReserveNeeds() {
    }

    /** Lo que gasta en un ciclo la población de esas colonias de cada recurso que necesita. */
    public static Map<String, Double> perCycle(List<Colony> sharing, ColonyEconomy.Catalog catalog) {
        Map<String, Double> out = new TreeMap<>();
        for (Colony c : sharing) {
            double turns = (double) ImperialCalendar.CYCLE_SECONDS / c.getGame().getColony().getPulseSeconds();
            for (ColonyEconomy.Need n : catalog.needs()) {
                out.merge(n.code(), n.demand(c.getPopulation()) * turns, Double::sum);
            }
        }
        return out;
    }

    /** Las unidades de cada reserva que van antes que el almacén. */
    static Map<String, Double> goals(Warehouse warehouse, List<ColonyStock> lines, Map<String, Double> perCycle) {
        Map<String, Double> out = new TreeMap<>();
        for (ReserveKind kind : ReserveKind.values()) {
            for (String code : kind.getCodes()) {
                int goal = lines.stream().filter(l -> l.getResourceCode().equals(code)).findFirst()
                        .map(l -> l.reserveGoal(kind)).orElse(ReserveGoal.initial(kind));
                out.put(code, ReserveGoal.units(goal, perCycle.getOrDefault(code, 0.0), warehouse.reserve(code)));
            }
        }
        return out;
    }
}
