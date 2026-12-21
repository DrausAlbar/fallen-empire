package com.microgames.fallenempire.battle.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.rules.BattleRules;

class ViewTextTest {

    @Test
    void decimalsUseACommaAndDropTrailingZeros() {
        assertEquals("120", ViewText.decimal(120));
        assertEquals("1,5", ViewText.decimal(1.5));
        assertEquals("0,25", ViewText.decimal(0.25));
        assertEquals("2,1", ViewText.decimal(2.10));
        assertEquals("0,33", ViewText.decimal(1.0 / 3));
        assertEquals("-1,5", ViewText.decimal(-1.5));
    }

    @Test
    void durationsAreShownInUt() {
        assertEquals(BattleRules.ut(3), ViewText.turnsLabel(3));
    }
}
