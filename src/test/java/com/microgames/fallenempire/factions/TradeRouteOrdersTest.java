package com.microgames.fallenempire.factions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.colony.rules.StorageLedger;
import com.microgames.fallenempire.economy.ReferencePrices;
import com.microgames.fallenempire.economy.catalog.RecipeInputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeOutputRepository;
import com.microgames.fallenempire.economy.catalog.RecipeRepository;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.factions.catalog.Faction;
import com.microgames.fallenempire.factions.catalog.FactionRepository;
import com.microgames.fallenempire.factions.catalog.seed.FactionCatalogBaseline;
import com.microgames.fallenempire.factions.rules.MarketRules;
import com.microgames.fallenempire.factions.rules.TradeKind;
import com.microgames.fallenempire.factions.rules.TradeRouteRules;
import com.microgames.fallenempire.game.engine.GameEvent;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.StarSystemRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Comprar y vender al Imperio Caído desde una colonia: el almacén, los créditos, las rutas y su final. */
class TradeRouteOrdersTest {

    private static final String METAL = "RES063";
    private static final long START_CREDITS = 1_000_000;
    private static final long NOW = 500;

    private final ColonyFixture f = new ColonyFixture(2);
    private final MemoryTable<TradeRoute> table = new MemoryTable<>("fe_trade_route", 1);
    private final Markets markets;
    private final TradeRouteOrders orders;
    private final TradeRouteDoneHandler handler;
    private final Colony ana = f.homeColony(100);
    private final Colony berto = f.homeColony(200);

    TradeRouteOrdersTest() {
        MemoryTable<Faction> factions = new MemoryTable<>("fe_faction", 1);
        FactionCatalogBaseline.seed(factions.repository(FactionRepository.class));
        ResourceRepository resources = f.catalog.economy.resources.repository(ResourceRepository.class);
        markets = new Markets(f.galaxies.repository(GalaxyRepository.class),
                f.systems.repository(StarSystemRepository.class), factions.repository(FactionRepository.class), resources,
                new ReferencePrices(resources, f.catalog.economy.recipes.repository(RecipeRepository.class),
                        f.catalog.economy.inputs.repository(RecipeInputRepository.class),
                        f.catalog.economy.outputs.repository(RecipeOutputRepository.class)));
        TradeRouteRepository routes = table.repository(TradeRouteRepository.class);
        orders = new TradeRouteOrders(routes, f.empires.repository(EmpireRepository.class), f.warehouse, markets,
                resources, f.queue, f.log);
        handler = new TradeRouteDoneHandler(routes, orders);
        empire(ana).setCredits(START_CREDITS);
        f.put(ana, METAL, 2000); // con sitio para 1000 más
    }

    private Empire empire(Colony c) {
        return f.empires.repository(EmpireRepository.class).findByPlayerId(c.getOwner().getId()).orElseThrow();
    }

    private StorageLedger ledger() {
        return f.warehouse.open(ana).ledger();
    }

    private Markets.Quote metal() {
        return markets.imperialQuotes().stream().filter(q -> q.code().equals(METAL)).findFirst().orElseThrow();
    }

    private List<String> order(TradeKind kind, int amount) {
        return orders.order(f.game, ana.getOwner(), ana, kind, METAL, amount, NOW);
    }

    /** Pasa el evento de fin de la primera ruta. */
    private void finish() {
        GameEvent e = f.events.rows().stream().filter(x -> x.getType().equals(TradeRouteOrders.DONE_EVENT)).findFirst()
                .orElseThrow();
        assertEquals(NOW + TradeRouteRules.SECONDS, e.getAtGameSeconds());
        handler.handle(f.game, e);
        handler.handle(f.game, e); // repetido, no hace nada
    }

    @Test
    void aPurchaseIsPaidAtOnceAndKeepsItsPlaceUntilItArrives() {
        double room = ledger().shelfRoom(METAL);
        assertEquals(List.of(), order(TradeKind.BUY, 400));
        long paid = MarketRules.cost(400, metal().buy());
        assertEquals(START_CREDITS - paid, empire(ana).getCredits());
        assertEquals(2000, ledger().amount(METAL), 1e-9, "aún no ha llegado");
        assertEquals(room - 400, ledger().shelfRoom(METAL), 1e-9);
        assertEquals(room - 400, f.warehouse.add(ana, METAL, 5000), 1e-9, "nadie más usa el sitio bloqueado");
        double before = ledger().amount(METAL);
        finish();
        assertEquals(before + 400, ledger().amount(METAL), 1e-9);
        assertEquals(0, ledger().blocked(METAL), 1e-9);
        assertTrue(table.rows().isEmpty(), "la ruta queda libre");
        assertEquals(1, f.logs.rows().stream().filter(l -> l.getTitle().startsWith("Compra recibida")).count());
    }

    @Test
    void aSaleTakesTheGoodsAtOnceAndPaysAtTheEnd() {
        assertEquals(List.of(), order(TradeKind.SELL, 1000));
        assertEquals(1000, ledger().amount(METAL), 1e-9);
        assertEquals(START_CREDITS, empire(ana).getCredits());
        finish();
        assertEquals(START_CREDITS + MarketRules.revenue(1000, metal().sell()), empire(ana).getCredits());
        assertEquals(1000, ledger().amount(METAL), 1e-9);
        assertEquals(1, f.logs.rows().stream().filter(l -> l.getTitle().startsWith("Venta terminada")).count());
    }

    @Test
    void thereAreThreeRoutesPerPlayer() {
        for (int i = 0; i < TradeRouteRules.ROUTES; i++) {
            assertEquals(List.of(), order(TradeKind.SELL, 10));
        }
        assertEquals(List.of(TradeRouteRules.NO_ROUTE), order(TradeKind.SELL, 10));
        assertEquals(List.of(TradeRouteRules.NO_ROUTE), order(TradeKind.BUY, 10));
        finish();
        assertEquals(List.of(), order(TradeKind.BUY, 10));
    }

    @Test
    void aRejectedOrderChangesNothing() {
        f.warehouse.add(ana, METAL, 5000);
        assertEquals(List.of(TradeRouteRules.NO_SPACE), order(TradeKind.BUY, 1));
        assertEquals(List.of(TradeRouteOrders.NOT_YOURS),
                orders.order(f.game, ana.getOwner(), berto, TradeKind.BUY, METAL, 1, NOW));
        assertEquals(List.of(TradeRouteRules.NOT_TRADED),
                orders.order(f.game, ana.getOwner(), ana, TradeKind.SELL, "RES000", 1, NOW), "el agua no se comercia");
        assertEquals(START_CREDITS, empire(ana).getCredits());
        assertTrue(table.rows().isEmpty());
        assertFalse(f.events.rows().stream().anyMatch(e -> e.getType().equals(TradeRouteOrders.DONE_EVENT)));
    }
}
