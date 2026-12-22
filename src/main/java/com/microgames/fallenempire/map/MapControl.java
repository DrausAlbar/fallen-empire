package com.microgames.fallenempire.map;

import java.util.Map;

/**
 * Quién domina qué, para dibujarlo en el mapa (paso 9.2): el jugador que mira y el nombre de cada jugador de la
 * partida. Lo implementa la etapa de control (paquete victory), que está por encima del mapa.
 */
@FunctionalInterface
public interface MapControl {

    Owners owners(long gameId, long userId);

    /** Id de jugador del que mira (0 si no juega en la partida) y nombre de cada jugador por su id. */
    record Owners(long viewerId, Map<Long, String> names) {

        public static final Owners NONE = new Owners(0, Map.of());

        /** "mine", "other" o "" (nadie), para la clase CSS. */
        public String kind(Long controllerId) {
            if (controllerId == null) {
                return "";
            }
            return controllerId == viewerId ? "mine" : "other";
        }

        /** "Dominado por ti", "Dominado por X" o "". */
        public String label(Long controllerId) {
            if (controllerId == null) {
                return "";
            }
            return controllerId == viewerId ? "Dominado por ti"
                    : "Dominado por " + names.getOrDefault(controllerId, "otro jugador");
        }
    }
}