package com.microgames.fallenempire.map;

import java.util.List;

/**
 * Flotas que se dibujan en la pantalla del mapa (docs/plan-colonias.md 5.4). La implementa el paquete de flotas, que
 * el mapa no puede importar; la vista del mapa decide cuáles ve cada jugador (las suyas y las de los sistemas que ve).
 */
public interface MapFleets {

    /**
     * Una flota en el mapa: el sistema donde está (o el último que dejó), el siguiente si viaja (0 = parada), lo
     * recorrido del tramo (0 a 1), si es del jugador y su texto.
     */
    record Marker(long systemId, long nextSystemId, double progress, boolean own, String label) {
    }

    List<Marker> markers(long gameId, long userId);
}