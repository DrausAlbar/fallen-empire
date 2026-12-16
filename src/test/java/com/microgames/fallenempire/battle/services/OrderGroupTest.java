package com.microgames.fallenempire.battle.services;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.MovementMode;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;
import com.microgames.fallenempire.battle.services.BattleViewService.OrderGroup;

/** Tipos de orden del menú: ataques, acciones, reconocimiento, movimientos y el resto. */
class OrderGroupTest {

    private static OrderGroup groupOf(String code, OrderBehavior behavior, MovementMode mode) {
        OrderType t = new OrderType();
        t.setCode(code);
        t.setBehavior(behavior);
        t.setMovementMode(mode);
        return BattleViewService.orderGroup(t);
    }

    @Test
    void eachOrderFallsInItsGroup() {
        assertEquals(OrderGroup.ATTACK, groupOf("BOMBARD", OrderBehavior.STANDARD, null));
        assertEquals(OrderGroup.ATTACK, groupOf("BARRAGE", OrderBehavior.BARRAGE, null));
        assertEquals(OrderGroup.ATTACK, groupOf("AIR_SUPERIORITY", OrderBehavior.EFFECT, null));
        assertEquals(OrderGroup.ACTION, groupOf("ENERGY_TRANSFER", OrderBehavior.ENERGY_TRANSFER, null));
        assertEquals(OrderGroup.ACTION, groupOf("DRAW_FIRE", OrderBehavior.EFFECT, null));
        assertEquals(OrderGroup.RECON, groupOf("RECON", OrderBehavior.STANDARD, null));
        assertEquals(OrderGroup.MOVEMENT, groupOf("ADVANCE", OrderBehavior.STANDARD, MovementMode.ADVANCE));
        assertEquals(OrderGroup.MOVEMENT, groupOf("FALL_BACK", OrderBehavior.FALL_BACK, null));
        assertEquals(OrderGroup.MOVEMENT, groupOf("WITHDRAW", OrderBehavior.WITHDRAW, null));
        assertEquals(OrderGroup.OTHER, groupOf("HOLD", OrderBehavior.HOLD, null));
        assertEquals(OrderGroup.OTHER, groupOf("REINFORCE", OrderBehavior.REINFORCE, null));
    }
}
