package com.microgames.fallenempire.factions;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.game.engine.GameEvent;
import com.microgames.fallenempire.game.engine.GameEventHandler;
import com.microgames.fallenempire.game.entities.Game;

/** Fin de una ruta comercial. Si ya no existe, el evento no hace nada. */
@Component
public class TradeRouteDoneHandler implements GameEventHandler {

    private final TradeRouteRepository routes;
    private final TradeRouteOrders orders;

    public TradeRouteDoneHandler(TradeRouteRepository routes, TradeRouteOrders orders) {
        this.routes = routes;
        this.orders = orders;
    }

    @Override
    public String type() {
        return TradeRouteOrders.DONE_EVENT;
    }

    @Override
    public void handle(Game game, GameEvent event) {
        if (event.getRefId() != null) {
            routes.findById(event.getRefId()).ifPresent(r -> orders.complete(game, r, event.getAtGameSeconds()));
        }
    }
}
