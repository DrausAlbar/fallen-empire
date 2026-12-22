package com.microgames.fallenempire.colony;

import com.microgames.fallenempire.game.entities.Game;

/**
 * Lo que otros paquetes del modo colonias hacen al nacer un imperio (por ejemplo, la flota inicial). Los implementan
 * paquetes de nivel más alto, que el de colonias no puede importar (ArchitectureTest).
 */
public interface EmpireFoundedListener {

    void founded(Game game, Empire empire, long atGameSeconds);
}