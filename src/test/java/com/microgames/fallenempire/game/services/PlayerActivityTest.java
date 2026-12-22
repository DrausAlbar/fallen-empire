package com.microgames.fallenempire.game.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** Solo las páginas de una partida cuentan como visita a esa partida. */
class PlayerActivityTest {

    @Test
    void gameIdComesFromTheGamePath() {
        assertEquals(12L, PlayerActivity.gameId("/games/12"));
        assertEquals(12L, PlayerActivity.gameId("/games/12/fleets"));
        assertNull(PlayerActivity.gameId("/games/12abc"));
        assertNull(PlayerActivity.gameId("/games"));
        assertNull(PlayerActivity.gameId("/battle/state"));
        assertNull(PlayerActivity.gameId(null));
    }
}