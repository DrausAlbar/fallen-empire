package com.microgames.fallenempire.game.services;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GameRepository;

/** Es un bean aparte para que @Transactional se aplique (no funciona en llamadas internas). */
@Service
public class GameTickProcessor {

    private static final Logger log = LoggerFactory.getLogger(GameTickProcessor.class);

    private final GameRepository gameRepository;

    public GameTickProcessor(GameRepository gameRepository) {
        this.gameRepository = gameRepository;
    }

    @Transactional
    public void process(Long gameId, Instant now) {
        Game game = gameRepository.findByIdForUpdate(gameId).orElse(null);
        if (game == null || game.getStatus() != GameStatus.RUNNING) {
            return; // cambió entre la consulta y el bloqueo
        }

        // Se calcula una sola vez y se usa en toda la pasada.
        long gameSeconds = game.currentGameSeconds(now);

        log.debug("Tick partida {} -> {} s de juego", gameId, gameSeconds);

        // Aquí irán, en este orden:
        //  1. eventos vencidos (executeAtGameSeconds <= gameSeconds), ordenados por instante
        //  2. comprobación de condiciones de victoria / fin de partida
    }
}