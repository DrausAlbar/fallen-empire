package com.microgames.fallenempire.diplomacy;

import com.microgames.fallenempire.diplomacy.rules.Relations;

/** Cómo están los jugadores de una partida en un momento (docs/plan-colonias.md P14b). */
@FunctionalInterface
public interface Diplomacy {

    Relations relations(long gameId, long nowGameSeconds);
}