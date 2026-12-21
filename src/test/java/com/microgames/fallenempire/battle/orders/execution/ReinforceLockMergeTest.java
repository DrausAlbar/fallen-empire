package com.microgames.fallenempire.battle.orders.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ReinforceLockMergeTest {

    @Test
    void theMergedGroupKeepsTheLowerOwnLock() {
        assertEquals(0.3, StackStateTransfer.mergedOwnLock(0.8, 0.3), 1e-9);
        assertEquals(0.3, StackStateTransfer.mergedOwnLock(0.3, 0.8), 1e-9);
    }

    @Test
    void aLockOnlyOneOfThemHadIsLost() {
        assertEquals(0.0, StackStateTransfer.mergedOwnLock(1.0, null), 1e-9);
    }
}
