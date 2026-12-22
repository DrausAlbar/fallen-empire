package com.microgames.fallenempire.fleet;

import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.map.StarSystem;

/**
 * Si una flota que solo pasa por un sistema queda detenida en él (paso 7.3). La implementa el combate (warfare), que
 * conoce las posturas de las flotas hostiles; el paquete de flotas no lo conoce (ArchitectureTest).
 */
public interface FleetInterception {

    /**
     * Si las flotas del sistema detienen a la que llega de paso; si es así, deja avisos a los imperios. Quien llama
     * para la flota en ese sistema.
     */
    boolean intercepts(Game game, MapFleet arriving, StarSystem at, long atGameSeconds);
}
