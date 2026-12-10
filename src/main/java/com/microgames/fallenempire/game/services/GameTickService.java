package com.microgames.fallenempire.game.services;

import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GameRepository;

@Service
public class GameTickService {

    private static final Logger log = LoggerFactory.getLogger(GameTickService.class);

    private final GameService gameService;
    private final GameRepository gameRepository;
    private final GameTickProcessor processor;

    public GameTickService(GameService gameService,
                           GameRepository gameRepository,
                           GameTickProcessor processor) {
        this.gameService = gameService;
        this.gameRepository = gameRepository;
        this.processor = processor;
    }

    public void tick(Instant now) {
        try {
            int started = gameService.startDueGames(now);
            if (started > 0) {
                log.info("Tick: {} partida(s) arrancada(s)", started);
            }
        } catch (Exception e) {
            log.error("Tick: fallo al arrancar partidas", e);
        }

        List<Long> running = gameRepository.findIdsByStatus(GameStatus.RUNNING);
        for (Long gameId : running) {
            try {
                processor.process(gameId, now); // una transacción por partida
            } catch (Exception e) {
                log.error("Tick: fallo procesando la partida {}", gameId, e);
            }
        }
    }
}