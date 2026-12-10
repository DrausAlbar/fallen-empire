package com.microgames.fallenempire.game.services;

import java.time.Instant;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class GameTickScheduler {

    private final GameTickService tickService;

    public GameTickScheduler(GameTickService tickService) {
        this.tickService = tickService;
    }

    /** fixedDelay: el siguiente tick empieza al terminar el anterior, nunca se solapan. */
    @Scheduled(initialDelay = 10_000, fixedDelayString = "${fe.tick.interval-ms:15000}")
    public void tick() {
        tickService.tick(Instant.now());
    }
}