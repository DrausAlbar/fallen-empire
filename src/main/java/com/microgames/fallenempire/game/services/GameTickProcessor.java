package com.microgames.fallenempire.game.services;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.services.BattleTurnService;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GameRepository;

/** Es un bean aparte para que @Transactional se aplique (no funciona en llamadas internas). */
@Service
public class GameTickProcessor {

    private static final Logger log = LoggerFactory.getLogger(GameTickProcessor.class);

    private final GameRepository gameRepository;
    private final BattleTurnService battleTurnService;
    private final BattleSeriesService battleSeries;

    public GameTickProcessor(GameRepository gameRepository, BattleTurnService battleTurnService,
                             BattleSeriesService battleSeries) {
        this.battleSeries = battleSeries;
        this.gameRepository = gameRepository;
        this.battleTurnService = battleTurnService;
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

        // 1. Turnos de batalla vencidos (cada batalla lleva su propio reloj en segundos de juego)
        battleTurnService.resolveDueTurns(gameId, gameSeconds);

        // 2. Pruebas de batalla: marcador, fin de la partida y siguiente batalla
        battleSeries.process(game, gameSeconds, now);

        // Aquí irán, después:
        //  - otros eventos vencidos (executeAtGameSeconds <= gameSeconds), ordenados por instante
        //  - comprobación de condiciones de victoria / fin de partida
    }
}
