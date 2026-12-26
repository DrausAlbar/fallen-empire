package com.microgames.fallenempire.factions;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyStocks;
import com.microgames.fallenempire.colony.ColonyStore;
import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.economy.catalog.ResourceRepository;
import com.microgames.fallenempire.factions.rules.MarketRules;
import com.microgames.fallenempire.factions.rules.TradeKind;
import com.microgames.fallenempire.factions.rules.TradeRouteRules;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.GameEventQueue;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;

/**
 * Comprar y vender al Imperio Caído desde una colonia ({@link TradeRouteRules}): encarga la operación, que ocupa una ruta
 * y programa su final, y la termina cuando llega su evento. Quien llama tiene la partida bloqueada.
 */
@Component
public class TradeRouteOrders {

    /** Evento del final de una ruta (refId = la ruta). */
    public static final String DONE_EVENT = "TRADE_ROUTE_DONE";

    static final String NO_EMPIRE = "No tienes un Dominio en esa partida.";
    static final String NOT_YOURS = "Esa colonia no es tuya.";

    private final TradeRouteRepository routes;
    private final EmpireRepository empires;
    private final ColonyStocks stocks;
    private final Markets markets;
    private final ResourceRepository resources;
    private final GameEventQueue events;
    private final EmpireLog log;

    public TradeRouteOrders(TradeRouteRepository routes, EmpireRepository empires, ColonyStocks stocks, Markets markets,
                            ResourceRepository resources, GameEventQueue events, EmpireLog log) {
        this.routes = routes;
        this.empires = empires;
        this.stocks = stocks;
        this.markets = markets;
        this.resources = resources;
        this.events = events;
        this.log = log;
    }

    /** Encarga una compra o una venta y devuelve los problemas que lo impiden. */
    public List<String> order(Game game, GamePlayer player, Colony colony, TradeKind kind, String resourceCode,
                              int amount, long now) {
        if (!colony.getOwner().getId().equals(player.getId())) {
            return List.of(NOT_YOURS);
        }
        Optional<Empire> empire = empires.findByPlayerId(player.getId());
        if (empire.isEmpty()) {
            return List.of(NO_EMPIRE);
        }
        Colony root = ColonyStocks.warehouseOf(colony);
        ColonyStore store = stocks.open(root);
        Optional<Markets.Quote> quote = markets.imperialQuotes().stream().filter(q -> q.code().equals(resourceCode))
                .findFirst();
        int inUse = (int) routes.countByOwnerId(player.getId());
        return switch (kind) {
            case BUY -> buy(game, player, root, empire.get(), store, quote, inUse, resourceCode, amount, now);
            case SELL -> sell(game, player, root, store, quote, inUse, resourceCode, amount, now);
        };
    }

    /** Paga ya y bloquea el sitio en el almacén. */
    private List<String> buy(Game game, GamePlayer player, Colony root, Empire empire, ColonyStore store,
                             Optional<Markets.Quote> quote, int inUse, String code, int amount, long now) {
        long cost = MarketRules.cost(amount, quote.map(Markets.Quote::buy).orElse(0.0));
        List<String> errors = TradeRouteRules.buy(inUse, quote.isPresent(), amount, store.ledger().shelfRoom(code),
                cost, empire.getCredits());
        if (errors.isEmpty()) {
            store.ledger().block(code, amount);
            empire.setCredits(empire.getCredits() - cost);
            start(new TradeRoute(game, player, root, TradeKind.BUY, code, amount, cost, now), now);
        }
        return errors;
    }

    /** Saca ya la mercancía y fija lo que se cobrará. */
    private List<String> sell(Game game, GamePlayer player, Colony root, ColonyStore store,
                              Optional<Markets.Quote> quote, int inUse, String code, int amount, long now) {
        long revenue = MarketRules.revenue(amount, quote.map(Markets.Quote::sell).orElse(0.0));
        List<String> errors = TradeRouteRules.sell(inUse, quote.isPresent(), amount, store.amount(code), revenue);
        if (errors.isEmpty()) {
            store.ledger().takeUpTo(code, amount);
            start(new TradeRoute(game, player, root, TradeKind.SELL, code, amount, revenue, now), now);
        }
        return errors;
    }

    private void start(TradeRoute route, long now) {
        TradeRoute saved = routes.save(route);
        events.schedule(saved.getGame(), saved.getEndsAtGameSeconds(), DONE_EVENT, saved.getId(), "", now);
    }

    /** Termina una ruta (lo llama su evento): entra la mercancía o los créditos, lo apunta en el registro y la libera. */
    public void complete(Game game, TradeRoute route, long at) {
        String colony = route.getColony().getName();
        String goods = route.getAmount() + " de " + name(route.getResourceCode());
        switch (route.getKind()) {
            case BUY -> {
                stocks.open(route.getColony()).ledger().deliver(route.getResourceCode(), route.getAmount());
                log.add(game, route.getOwner(), at, LogKind.REPORT, "Compra recibida en " + colony,
                        "Llegan " + goods + " del Imperio Caído.");
            }
            case SELL -> {
                empires.findByPlayerId(route.getOwner().getId())
                        .ifPresent(e -> e.setCredits(e.getCredits() + route.getCredits()));
                log.add(game, route.getOwner(), at, LogKind.REPORT, "Venta terminada en " + colony,
                        "El Imperio Caído paga " + route.getCredits() + " créditos por " + goods + ".");
            }
        }
        routes.delete(route);
    }

    private String name(String code) {
        return resources.findByCode(code).map(Resource::getName).orElse(code);
    }
}
