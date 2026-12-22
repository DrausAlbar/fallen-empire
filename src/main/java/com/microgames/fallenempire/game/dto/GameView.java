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
        int bestOf,                  // pruebas de batalla: al mejor de N batallas
        List<PlayerScore> scores,    // jugadores y victorias, por orden de llegada
        String winnerName,           // null mientras no haya ganador
        boolean spectator,           // personal que la ve sin jugar en ella
        List<BattleResult> battles,   // batallas de la partida, de la primera a la última
        boolean hasMap,               // colonias: la partida tiene mapa (galaxy.html)
        String imperialDate) {        // colonias: fecha imperial (Ciclo · Jornada); null en las demás

    public record PlayerScore(String name, int wins, boolean you, PlayerRecord record) {
    }

    /** Una batalla de la partida: jugadores a cada lado y ganador ("Empate" o "En curso" si no lo hay). */
    /** type: tipo de batalla (BattleGoal), "Batalla espacial". */
    public record BattleResult(int number, String type, String place, String left, String right, String winner, boolean finished,
                               boolean draw) {
    }
}
