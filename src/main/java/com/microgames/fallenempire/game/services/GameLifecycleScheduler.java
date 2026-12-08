package com.microgames.fallenempire.game.services;

import java.time.Instant;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class GameLifecycleScheduler {

    private final GameService gameService;

    public GameLifecycleScheduler(GameService gameService) {
        this.gameService = gameService;
    }

    /** Cada minuto arranca las partidas en LOBBY cuya hora de inicio ya llegó. */
    @Scheduled(initialDelay = 10_000, fixedDelay = 60_000)
    public void startDueGames() {
        gameService.startDueGames(Instant.now());
    }
}
