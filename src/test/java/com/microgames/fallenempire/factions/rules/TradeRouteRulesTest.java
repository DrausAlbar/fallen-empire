package com.microgames.fallenempire.factions.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Qué se puede encargar en una ruta comercial con el Imperio Caído. */
class TradeRouteRulesTest {

    @Test
    void buyingNeedsARouteSpaceAndCredits() {
        assertEquals(List.of(), TradeRouteRules.buy(2, true, 1000, 1000, 500, 500));
        assertEquals(List.of(TradeRouteRules.NO_ROUTE), TradeRouteRules.buy(3, true, 10, 1000, 5, 500));
        assertEquals(List.of(TradeRouteRules.NO_SPACE), TradeRouteRules.buy(0, true, 101, 100.5, 5, 500));
        assertEquals(List.of(MarketRules.NO_CREDITS), TradeRouteRules.buy(0, true, 10, 1000, 501, 500));
        assertEquals(List.of(TradeRouteRules.NOT_TRADED), TradeRouteRules.buy(0, false, 10, 1000, 0, 500));
    }

    @Test
    void aRouteCarriesBetweenOneAndItsCapacity() {
        assertEquals(List.of(TradeRouteRules.BAD_AMOUNT), TradeRouteRules.buy(0, true, 1001, 5000, 5, 500));
        assertEquals(List.of(TradeRouteRules.BAD_AMOUNT), TradeRouteRules.buy(0, true, 0, 5000, 0, 500));
        assertEquals(List.of(TradeRouteRules.BAD_AMOUNT), TradeRouteRules.sell(0, true, -5, 5000, 5));
    }

    @Test
    void sellingNeedsTheGoodsAndAtLeastOneCredit() {
        assertEquals(List.of(), TradeRouteRules.sell(0, true, 100, 100, 50));
        assertEquals(List.of(TradeRouteRules.NO_STOCK), TradeRouteRules.sell(0, true, 100, 99.9, 50));
        assertEquals(List.of(TradeRouteRules.NO_REVENUE), TradeRouteRules.sell(0, true, 1, 100, 0));
    }

    @Test
    void theProgressStaysBetweenZeroAndAHundred() {
        assertEquals(0, TradeRouteRules.percent(100, 200, 50));
        assertEquals(25, TradeRouteRules.percent(100, 200, 125));
        assertEquals(100, TradeRouteRules.percent(100, 200, 900));
    }
}
