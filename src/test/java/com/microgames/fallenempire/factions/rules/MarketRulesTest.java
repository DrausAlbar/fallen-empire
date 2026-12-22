package com.microgames.fallenempire.factions.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Precio fijo ± margen y lo que impide comprar o vender. */
class MarketRulesTest {

    private static MarketRules.Fleet idle(double capacity, String cargo, double amount) {
        return new MarketRules.Fleet(false, false, false, capacity, cargo, amount);
    }

    @Test
    void theFactionSellsAboveAndBuysBelowTheReference() {
        assertEquals(113, MarketRules.sellPrice(100, 13), 1e-9);
        assertEquals(87, MarketRules.buyPrice(100, 13), 1e-9);
        assertEquals(12, MarketRules.cost(10, 1.13), "comprar redondea hacia arriba");
        assertEquals(8, MarketRules.revenue(10, 0.87), "vender redondea hacia abajo");
        assertEquals(113, MarketRules.cost(100, 1.13), "sin redondeos de más por los decimales");
    }

    @Test
    void buyingNeedsHoldSpaceTheSameResourceAndCredits() {
        assertEquals(List.of(), MarketRules.buy(idle(100, null, 0), true, "R1", 100, 50, 50));
        assertEquals(List.of(), MarketRules.buy(idle(100, "R1", 40), true, "R1", 60, 50, 50));
        assertEquals(List.of(MarketRules.NO_SPACE), MarketRules.buy(idle(100, "R1", 40), true, "R1", 61, 1, 50));
        assertEquals(List.of(MarketRules.MIXED), MarketRules.buy(idle(100, "R2", 1), true, "R1", 1, 1, 50));
        assertEquals(List.of(MarketRules.NO_CREDITS), MarketRules.buy(idle(100, null, 0), true, "R1", 1, 51, 50));
        assertEquals(List.of(MarketRules.NO_HOLD), MarketRules.buy(idle(0, null, 0), true, "R1", 1, 1, 50));
        assertEquals(List.of(MarketRules.NOT_TRADED), MarketRules.buy(idle(100, null, 0), false, "R1", 1, 1, 50));
        assertEquals(List.of(MarketRules.BAD_AMOUNT), MarketRules.buy(idle(100, null, 0), true, "R1", 0, 0, 50));
        List<String> moving = MarketRules.buy(new MarketRules.Fleet(true, true, true, 100, null, 0), true, "R1", 1, 1,
                50);
        assertTrue(moving.containsAll(List.of(MarketRules.MOVING, MarketRules.ENGAGED, MarketRules.BUSY)));
    }

    @Test
    void sellingNeedsThatCargo() {
        assertEquals(List.of(), MarketRules.sell(idle(100, "R1", 40), true, 40));
        assertEquals(List.of(MarketRules.NO_CARGO), MarketRules.sell(idle(100, "R1", 40), true, 41));
        assertEquals(List.of(MarketRules.NO_CARGO), MarketRules.sell(idle(100, null, 0), true, 1));
        assertEquals(List.of(MarketRules.NOT_TRADED), MarketRules.sell(idle(100, "R1", 40), false, 1));
    }
}