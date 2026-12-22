package com.microgames.fallenempire.colony.rules;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reparto de los sectores iniciales (docs/plan-colonias.md 2.2 y 2.3): cada jugador elige uno libre al unirse; al
 * empezar la partida, los que no eligieron reciben los libres por orden. Los que nadie ocupa quedan neutrales.
 */
public final class StartSectors {

    private StartSectors() {
    }

    /** Por qué no se puede elegir ese sector, o {@code null} si se puede. */
    public static String problem(long sectorId, List<Long> startSectorIds, Set<Long> taken) {
        if (!startSectorIds.contains(sectorId)) {
            return "Ese sector no es inicial.";
        }
        if (taken.contains(sectorId)) {
            return "Ese sector ya lo ha elegido otro jugador.";
        }
        return null;
    }

    /** Los sectores iniciales libres, en su orden. */
    public static List<Long> free(List<Long> startSectorIds, Set<Long> taken) {
        return startSectorIds.stream().filter(id -> !taken.contains(id)).toList();
    }

    /**
     * Sector para cada jugador sin él (por orden de llegada), de los libres por orden. Si faltan sectores, los
     * últimos se quedan sin ninguno (no pasa: el mapa se genera para todas las plazas).
     */
    public static Map<Long, Long> assign(List<Long> playersWithout, List<Long> startSectorIds, Set<Long> taken) {
        Map<Long, Long> out = new LinkedHashMap<>();
        Iterator<Long> free = new ArrayList<>(free(startSectorIds, taken)).iterator();
        for (Long player : playersWithout) {
            if (!free.hasNext()) {
                break;
            }
            out.put(player, free.next());
        }
        return out;
    }
}