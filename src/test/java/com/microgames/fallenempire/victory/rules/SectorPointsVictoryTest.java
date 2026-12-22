package com.microgames.fallenempire.victory.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.game.entities.VictoryType;
import com.microgames.fallenempire.victory.rules.VictoryStandings.Score;

class SectorPointsVictoryTest {

    private final SectorPointsVictory victory = new SectorPointsVictory();

    private static VictoryStandings standings(long goal, boolean timeUp, Score... scores) {
        return new VictoryStandings(List.of(scores), goal, timeUp);
    }

    @Test
    void nobodyWinsBeforeTheGoalOrTheEnd() {
        assertFalse(victory.evaluate(standings(100, false, new Score(1, 99), new Score(2, 40))).decided());
        assertFalse(victory.evaluate(standings(0, false, new Score(1, 500))).decided());
        assertFalse(victory.evaluate(standings(100, true)).decided());
    }

    @Test
    void reachingTheGoalWins() {
        VictoryResult r = victory.evaluate(standings(100, false, new Score(1, 60), new Score(2, 120)));
        assertEquals(List.of(2L), r.winners());
        assertTrue(r.reason().contains("100"));
    }

    @Test
    void atTheEndTheMostPointsWinAndATieIsShared() {
        assertEquals(List.of(1L), victory.evaluate(standings(0, true, new Score(1, 80), new Score(2, 30))).winners());
        assertEquals(List.of(2L, 3L), victory.evaluate(
                standings(500, true, new Score(3, 80), new Score(1, 10), new Score(2, 80))).winners());
    }

    @Test
    void isTheConditionOfItsVictoryType() {
        assertSame(VictoryType.SECTOR_POINTS, victory.type());
        assertEquals("SECTOR_POINTS", victory.code());
        assertTrue(VictoryConditions.forType(VictoryType.SECTOR_POINTS).orElseThrow() instanceof SectorPointsVictory);
        assertTrue(VictoryConditions.forType(VictoryType.BATTLE_WINS).isEmpty());
        assertTrue(VictoryConditions.forType(null).isEmpty());
    }
}