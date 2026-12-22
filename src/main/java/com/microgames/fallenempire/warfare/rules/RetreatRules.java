package com.microgames.fallenempire.warfare.rules;

import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;

import com.microgames.fallenempire.fleet.rules.FleetStance;
import com.microgames.fallenempire.fleet.rules.Routes;

/**
 * Cuándo se retira una flota de un combate automático según su postura (docs/plan-colonias.md 7.2) y adónde va. Se
 * compara el valor de las naves del imperio en el sistema con el de las naves armadas hostiles. Puras.
 * <ul>
 *   <li>Evitar el combate: si está en inferioridad al empezar la ronda, se retira sin disparar (recibe
 *   RETREAT_EXPOSURE del fuego).</li>
 *   <li>Combatir con prudencia: tras una ronda, si ha perdido PRUDENT_LOSS_SHARE del valor con que empezó.</li>
 *   <li>Retirarse en inferioridad: tras una ronda, si lo hostil vale RETREAT_INFERIORITY veces lo propio.</li>
 *   <li>Luchar a muerte: nunca.</li>
 * </ul>
 */
public final class RetreatRules {

    /** Evitar el combate: inferioridad = lo hostil armado vale más que esto × lo propio. */
    public static final double AVOID_INFERIORITY = 1.0;
    /** Combatir con prudencia: parte del valor inicial perdida con la que se retira. */
    public static final double PRUDENT_LOSS_SHARE = 0.3;
    /** Retirarse en inferioridad: lo hostil armado vale al menos esto × lo propio. */
    public static final double RETREAT_INFERIORITY = 1.5;

    private RetreatRules() {
    }

    /** Antes de la ronda: solo "Evitar el combate" se va sin disparar. */
    public static boolean beforeRound(FleetStance stance, double ownValue, double hostileArmedValue) {
        return stance == FleetStance.AVOID && hostileArmedValue > ownValue * AVOID_INFERIORITY;
    }

    /** Tras la ronda, con el valor inicial de la flota y el que le queda. */
    public static boolean afterRound(FleetStance stance, double startValue, double fleetValue, double ownValue,
                                     double hostileArmedValue) {
        if (hostileArmedValue <= 0 || stance == null) {
            return false;
        }
        return switch (stance) {
            case TO_THE_DEATH -> false;
            case PRUDENT -> startValue > 0 && fleetValue <= startValue * (1 - PRUDENT_LOSS_SHARE);
            case RETREAT -> hostileArmedValue >= ownValue * RETREAT_INFERIORITY;
            case AVOID -> hostileArmedValue > ownValue * AVOID_INFERIORITY;
        };
    }

    /**
     * Adónde se retira: el primer salto del camino al sistema propio más cercano (con colonia del imperio); si no hay
     * ninguno al que llegar, el vecino más cercano. Vacío si el sistema no tiene rutas.
     */
    public static OptionalLong destination(Map<Long, List<Routes.Edge>> graph, long from, Set<Long> ownSystems) {
        long best = -1;
        double bestLength = Double.MAX_VALUE;
        for (long target : ownSystems) {
            if (target == from) {
                continue;
            }
            List<Long> path = Routes.shortestPath(graph, from, target);
            if (path.isEmpty()) {
                continue;
            }
            double length = 0;
            long at = from;
            for (long next : path) {
                length += Routes.length(graph, at, next);
                at = next;
            }
            if (length < bestLength || (length == bestLength && path.get(0) < best)) {
                bestLength = length;
                best = path.get(0);
            }
        }
        if (best >= 0) {
            return OptionalLong.of(best);
        }
        return graph.getOrDefault(from, List.of()).stream()
                .min((a, b) -> a.length() != b.length() ? Double.compare(a.length(), b.length())
                        : Long.compare(a.to(), b.to()))
                .map(e -> OptionalLong.of(e.to())).orElse(OptionalLong.empty());
    }
}
