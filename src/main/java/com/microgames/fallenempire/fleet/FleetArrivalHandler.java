package com.microgames.fallenempire.fleet;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.game.engine.GameEvent;
import com.microgames.fallenempire.game.engine.GameEventHandler;
import com.microgames.fallenempire.game.entities.Game;

/** Llegada de una flota al final de un tramo. Si la flota ya no existe o no llega en ese instante, no hace nada. */
@Component
public class FleetArrivalHandler implements GameEventHandler {

    private final MapFleetRepository fleets;
    private final FleetOrders orders;

    public FleetArrivalHandler(MapFleetRepository fleets, FleetOrders orders) {
        this.fleets = fleets;
        this.orders = orders;
    }

    @Override
    public String type() {
        return FleetOrders.ARRIVAL_EVENT;
    }

    @Override
    public void handle(Game game, GameEvent event) {
        if (event.getRefId() == null) {
            return;
        }
        fleets.findById(event.getRefId())
                .filter(f -> f.moving() && f.getLegEndAtGameSeconds() == event.getAtGameSeconds())
                .ifPresent(f -> orders.arrive(game, f, event.getAtGameSeconds()));
    }
}