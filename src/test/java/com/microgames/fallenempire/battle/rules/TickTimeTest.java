package com.microgames.fallenempire.battle.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Tick, ronda y fase: los bordes. */
class TickTimeTest {

    @Test
    void ticksBelongToTheirRound() {
        assertEquals(1, BattleRules.roundOfTick(1));
        assertEquals(1, BattleRules.roundOfTick(60), "el último tick de la ronda 1");
        assertEquals(2, BattleRules.roundOfTick(61));
        assertEquals(BattleRules.MAX_ROUNDS, BattleRules.roundOfTick(BattleRules.MAX_TICKS));
    }

    @Test
    void phasesAreSixRounds() {
        assertEquals(1, BattleRules.phaseOfTick(360));
        assertEquals(2, BattleRules.phaseOfTick(361));
    }

    @Test
    void currentRoundIsTheOneOfTheNextTick() {
        assertEquals(1, BattleRules.currentRound(0));
        assertEquals(1, BattleRules.currentRound(59));
        assertEquals(2, BattleRules.currentRound(60));
        assertEquals(0, BattleRules.ticksIntoRound(60));
        assertEquals(59, BattleRules.ticksIntoRound(59));
        assertEquals(BattleRules.MAX_ROUNDS, BattleRules.currentRound(BattleRules.MAX_TICKS), "no pasa de la última");
    }

    @Test
    void aTickLastsFiveRealSeconds() {
        assertEquals(5, BattleRules.tickGameSeconds(1.0));
        assertEquals(50, BattleRules.tickGameSeconds(10.0));
    }
}
