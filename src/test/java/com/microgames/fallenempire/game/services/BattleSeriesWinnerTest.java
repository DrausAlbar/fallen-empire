package com.microgames.fallenempire.game.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.game.entities.GamePlayer;

class BattleSeriesWinnerTest {

    private static GamePlayer player(long userId, int wins) {
        GamePlayer p = new GamePlayer();
        p.setUserId(userId);
        p.setBattleWins(wins);
        return p;
    }

    private static Long winner(int winsA, int winsB, int finished) {
        return BattleSeriesService.seriesWinner(player(1, winsA), player(2, winsB), finished, 5);
    }

    @Test
    void threeWinsOutOfFiveDecideTheSeriesEarly() {
        assertEquals(1L, winner(3, 0, 3));
        assertEquals(2L, winner(1, 3, 4));
    }

    @Test
    void theSeriesGoesOnWhileTheOtherCanStillCatchUp() {
        assertNull(winner(2, 0, 2));
        assertNull(winner(2, 1, 4));   // un empate: la última batalla aún puede igualar
    }

    @Test
    void afterFiveBattlesTheOneAheadWinsEvenWithDraws() {
        assertEquals(1L, winner(2, 1, 5));   // dos empates
        assertEquals(2L, winner(0, 1, 5));   // cuatro empates
    }

    @Test
    void afterFiveBattlesEqualWinsIsADraw() {
        assertNull(winner(2, 2, 5));
        assertNull(winner(0, 0, 5));
    }
}
