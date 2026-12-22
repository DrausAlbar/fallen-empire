package com.microgames.fallenempire.game.engine;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.game.entities.Game;

/** Programa eventos de una partida de colonias. */
@Component
public class GameEventQueue {

    private final GameEventRepository events;

    public GameEventQueue(GameEventRepository events) {
        this.events = events;
    }

    /**
     * Programa un evento para el segundo de juego {@code at}; {@code now} es el instante actual de la partida (si
     * {@code at} ya pasó, se ejecuta en el siguiente tic).
     */
    public GameEvent schedule(Game game, long at, String type, Long refId, String data, long now) {
        if (type == null || type.isBlank() || type.length() > GameEvent.MAX_TYPE) {
            throw new IllegalArgumentException("Tipo de evento no válido: " + type);
        }
        if (data != null && data.length() > GameEvent.MAX_DATA) {
            throw new IllegalArgumentException("Datos del evento demasiado largos: " + data.length());
        }
        return events.save(new GameEvent(game, at, type, refId, data, now));
    }
}