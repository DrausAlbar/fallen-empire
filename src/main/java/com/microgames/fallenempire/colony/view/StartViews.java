package com.microgames.fallenempire.colony.view;

import java.util.List;

/** Elección del sector inicial en la pantalla del mapa (galaxy.html). */
public final class StartViews {

    private StartViews() {
    }

    /**
     * Lo que ve un jugador de la partida: si tiene que elegir sector, los sectores iniciales (libres o no) y, si ya
     * tiene imperio, su sector y su planeta natal.
     */
    public record StartChoice(boolean mustChoose, List<StartOption> options, String homeSector, String homePlanet,
                              long homeSystemId) {
    }

    public record StartOption(long sectorId, String name, boolean free) {
    }
}