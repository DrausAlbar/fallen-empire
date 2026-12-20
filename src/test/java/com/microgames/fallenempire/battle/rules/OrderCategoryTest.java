package com.microgames.fallenempire.battle.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.battle.entities.OrderCategory;
import com.microgames.fallenempire.battle.entities.OrderType;

/** Las órdenes que se ofrecen son las que tienen categoría, y salen por categoría y por su posición en ella. */
class OrderCategoryTest {

    private static OrderType order(String code, OrderCategory category, int menuOrder) {
        OrderType t = new OrderType();
        t.setCode(code);
        t.setCategory(category);
        t.setMenuOrder(menuOrder);
        return t;
    }

    @Test
    void onlyCategorizedOrdersAreEnabled() {
        assertTrue(BattleRules.orderEnabled(order("HOLD", OrderCategory.MOVEMENT, 1)));
        assertTrue(BattleRules.orderEnabled(order("PATROL", OrderCategory.MISSION, 1)));
        assertFalse(BattleRules.orderEnabled(order("BOMBARD", null, 0)));   // antigua, en rediseño
        assertFalse(BattleRules.orderEnabled(null));
    }

    @Test
    void theMenuGoesByCategoryThenByPosition() {
        List<OrderType> menu = new ArrayList<>(List.of(
                order("PATROL", OrderCategory.MISSION, 1),
                order("WITHDRAW", OrderCategory.MOVEMENT, 4),
                order("HOLD", OrderCategory.MOVEMENT, 1),
                order("ADVANCE", OrderCategory.MOVEMENT, 2)));
        menu.sort(BattleRules.MENU_ORDER);
        assertEquals(List.of("HOLD", "ADVANCE", "WITHDRAW", "PATROL"), menu.stream().map(OrderType::getCode).toList());
    }
}
