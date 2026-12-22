package com.microgames.fallenempire.fleet;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.game.engine.GameEvent;
import com.microgames.fallenempire.game.engine.GameEventHandler;
import com.microgames.fallenempire.game.entities.Game;

/** Fin de una nave del astillero. Si el pedido ya no existe (se canceló) o no termina en ese instante, no hace nada. */
@Component
public class ShipBuiltHandler implements GameEventHandler {

    private final ShipOrderRepository orders;
    private final ShipyardOrders shipyards;

    public ShipBuiltHandler(ShipOrderRepository orders, ShipyardOrders shipyards) {
        this.orders = orders;
        this.shipyards = shipyards;
    }

    @Override
    public String type() {
        return ShipyardOrders.SHIP_EVENT;
    }

    @Override
    public void handle(Game game, GameEvent event) {
        if (event.getRefId() == null) {
            return;
        }
        orders.findById(event.getRefId())
                .filter(o -> o.running() && o.getEndsAtGameSeconds() == event.getAtGameSeconds())
                .ifPresent(o -> shipyards.complete(game, o, event.getAtGameSeconds()));
    }
}