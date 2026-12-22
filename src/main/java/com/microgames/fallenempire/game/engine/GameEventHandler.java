package com.microgames.fallenempire.game.engine;

import com.microgames.fallenempire.game.entities.Game;

/**
 * Manejador de un tipo de evento: un bean por tipo, en el paquete de su mecánica. El motor lo llama con la partida
 * bloqueada, en el orden de los eventos; el instante es el del evento ({@link GameEvent#getAtGameSeconds()}). Puede
 * programar más eventos ({@link GameEventQueue}), también para el mismo instante.
 */
public interface GameEventHandler {

    /** El tipo que maneja (único entre los manejadores). */
    String type();

    void handle(Game game, GameEvent event);
}