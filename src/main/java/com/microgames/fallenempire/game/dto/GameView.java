package com.microgames.fallenempire.game.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.player.PlayerRecord;

/** Datos de la pantalla de una partida. Se calcula en el servidor para no exponer entidades. */
public record GameView(
        Long id,
        String name,
        GameStatus status,
        double speedFactor,
        long gameSeconds,
        LocalDateTime startsAt,
        boolean battleTest,          // pruebas de batalla: batallas seguidas entre dos jugadores
        int winsToWin,               // victorias necesarias para ganar (pruebas de batalla)
        List<PlayerScore> scores,    // jugadores y victorias, por orden de llegada
        String winnerName,           // null mientras no haya ganador
        boolean spectator) {         // personal que la ve sin jugar en ella

    public record PlayerScore(String name, int wins, boolean you, PlayerRecord record) {
    }
}
