package com.microgames.fallenempire.game;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.game.entities.Game;

class GameClockTest {

    private static final Instant T0 = Instant.parse("2026-12-10T10:00:00Z");

    @Test
    void lobbyClockIsFrozenAtZero() {
        Game game = new Game();
        game.setSpeedFactor(4.0);
        assertEquals(0, game.currentGameSeconds(T0.plusSeconds(7200)));
    }

    @Test
    void runningClockAdvancesWithSpeedFactor() {
        Game game = new Game();
        game.setSpeedFactor(4.0);
        game.start(T0);
        assertEquals(0, game.currentGameSeconds(T0));
        assertEquals(4 * 3600, game.currentGameSeconds(T0.plusSeconds(3600)));
    }

    @Test
    void changingSpeedKeepsAccumulatedTime() {
        Game game = new Game();
        game.setSpeedFactor(1.0);
        game.start(T0);

        Instant t1 = T0.plusSeconds(3600);
        game.changeSpeed(4.0, t1);
        assertEquals(3600, game.currentGameSeconds(t1));

        Instant t2 = T0.plusSeconds(7200);
        assertEquals(3600 + 4 * 3600, game.currentGameSeconds(t2));
    }

    @Test
    void finishedClockIsFrozen() {
        Game game = new Game();
        game.setSpeedFactor(2.0);
        game.start(T0);
        game.finish(T0.plusSeconds(100));
        assertEquals(200, game.currentGameSeconds(T0.plusSeconds(99999)));
    }

    @Test
    void realInstantEstimateUsesCurrentSpeed() {
        Game game = new Game();
        game.setSpeedFactor(4.0);
        game.start(T0);
        assertEquals(T0.plusSeconds(3600), game.realInstantAt(4 * 3600, T0));
    }
}
