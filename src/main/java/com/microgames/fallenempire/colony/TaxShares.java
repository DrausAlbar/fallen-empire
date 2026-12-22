package com.microgames.fallenempire.colony;

import java.util.Map;

import com.microgames.fallenempire.game.engine.PulseContext;

/**
 * Reparto de los impuestos de un pulso entre jugadores antes de cobrarlos (lo usa el tributo del protectorado, paso
 * 11). Cambia el mapa id de jugador → impuestos.
 */
@FunctionalInterface
public interface TaxShares {

    void share(PulseContext context, Map<Long, Double> taxes);
}