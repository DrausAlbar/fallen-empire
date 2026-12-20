package com.microgames.fallenempire.presence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;

import org.junit.jupiter.api.Test;

/** Jugadores conectados: cuenta usuarios distintos con actividad reciente. */
class OnlinePlayersTest {

    private final Instant t0 = Instant.parse("2026-12-19T12:00:00Z");

    @Test
    void countsDistinctUsersSeenRecently() {
        OnlinePlayers online = new OnlinePlayers();
        online.touch(1L, t0);
        online.touch(1L, t0.plusSeconds(5));   // el mismo, otra petición
        online.touch(2L, t0.plusSeconds(10));
        online.touch(null, t0);                 // sin usuario: no cuenta
        assertEquals(2, online.count(t0.plusSeconds(20)));
    }

    @Test
    void forgetsUsersWithoutActivityInTheWindow() {
        OnlinePlayers online = new OnlinePlayers();
        online.touch(1L, t0);
        online.touch(2L, t0.plus(OnlinePlayers.ACTIVE_WINDOW));
        assertEquals(1, online.count(t0.plus(OnlinePlayers.ACTIVE_WINDOW).plusSeconds(1)));
    }
}
