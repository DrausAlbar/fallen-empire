package com.microgames.fallenempire.battle.orders;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.OrderSource;
import com.microgames.fallenempire.battle.entities.OrderType;

/**
 * Orden efectiva de un grupo en este turno.
 *
 * @param orderType null = el grupo sigue con la misión en curso (no hay orden nueva)
 * @param rejected  por qué la orden pedida no valió (null si valió o si no se pidió ninguna)
 */
public record ResolvedOrder(
        OrderType orderType,
        int percent,
        BattleStack targetStack,
        OrderSource source,
        OrderRejection rejected) {

    public static ResolvedOrder continueMission(OrderRejection rejected) {
        return new ResolvedOrder(null, 100, null, OrderSource.DEFAULT, rejected);
    }

    public boolean continuesMission() {
        return orderType == null;
    }
}
