package com.microgames.fallenempire.battle.orders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.rules.BattleRules;

class SplitRulesTest {

    private static final int TURN = 10;

    @Test
    void separaDeUnaATodasMenosUna() {
        BattleStack s = stack(7, StackStatus.IN_POSITION);
        assertEquals(6, SplitRules.maxShips(s));
        assertTrue(SplitRules.validate(s, 1, 5, TURN).isEmpty());
        assertTrue(SplitRules.validate(s, 6, 5, TURN).isEmpty());
        assertEquals(Optional.of(SplitRules.COUNT_INVALID), SplitRules.validate(s, 0, 5, TURN));
        assertEquals(Optional.of(SplitRules.COUNT_INVALID), SplitRules.validate(s, 7, 5, TURN));
    }

    @Test
    void conUnaSolaNaveNoSeDivide() {
        assertEquals(Optional.of(SplitRules.TOO_SMALL),
                SplitRules.validate(stack(1, StackStatus.IN_POSITION), 1, 5, TURN));
    }

    @Test
    void ocupadoNoSeDivide() {
        assertEquals(Optional.of(SplitRules.BUSY), SplitRules.validate(stack(7, StackStatus.ON_MISSION), 3, 5, TURN));
        BattleStack barrage = stack(7, StackStatus.IN_POSITION);
        barrage.setBarrageTurn(TURN + 2);
        assertEquals(Optional.of(SplitRules.BUSY), SplitRules.validate(barrage, 3, 5, TURN));
        BattleStack effect = stack(7, StackStatus.IN_POSITION);
        effect.setEffectUntilTurn(TURN + 2);
        assertEquals(Optional.of(SplitRules.BUSY), SplitRules.validate(effect, 3, 5, TURN));
    }

    @Test
    void respetaElTopeDeGruposDelBando() {
        BattleStack s = stack(7, StackStatus.IN_POSITION);
        assertEquals(Optional.of(SplitRules.GROUP_LIMIT),
                SplitRules.validate(s, 3, BattleRules.MAX_GROUPS_PER_SIDE, TURN));
        assertTrue(SplitRules.validate(s, 3, BattleRules.MAX_GROUPS_PER_SIDE - 1, TURN).isEmpty());
    }

    private static BattleStack stack(int ships, StackStatus status) {
        BattleStack s = new BattleStack();
        s.setShipCount(ships);
        s.setStatus(status);
        return s;
    }
}
