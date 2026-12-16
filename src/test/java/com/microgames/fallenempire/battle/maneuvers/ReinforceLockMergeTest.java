package com.microgames.fallenempire.battle.maneuvers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ReinforceLockMergeTest {

    @Test
    void theMergedGroupKeepsTheLowerOwnLock() {
        assertEquals(0.3, OrderExecutionService.mergedOwnLock(0.8, 0.3), 1e-9);
        assertEquals(0.3, OrderExecutionService.mergedOwnLock(0.3, 0.8), 1e-9);
    }

    @Test
    void aLockOnlyOneOfThemHadIsLost() {
        assertEquals(0.0, OrderExecutionService.mergedOwnLock(1.0, null), 1e-9);
    }
}
