package com.microgames.fallenempire.fleet;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.microgames.fallenempire.game.engine.GameEvent;
import com.microgames.fallenempire.game.engine.GameEventHandler;
import com.microgames.fallenempire.game.entities.Game;

/**
 * Llegada de una flota al final de un tramo. Si la flota ya no existe o no llega en ese instante, no hace nada. Si solo
 * pasa por el sistema y la interceptan ({@link FleetInterception}, paso 7.3), se queda en él.
 */
@Component
public class FleetArrivalHandler implements GameEventHandler {

    private final MapFleetRepository fleets;
    private final FleetOrders orders;
    private final List<FleetInterception> interceptions;

    @Autowired
    public FleetArrivalHandler(MapFleetRepository fleets, FleetOrders orders, List<FleetInterception> interceptions) {
        this.fleets = fleets;
        this.orders = orders;
        this.interceptions = List.copyOf(interceptions);
    }

    /** Sin intercepciones (pruebas de movimiento). */
    public FleetArrivalHandler(MapFleetRepository fleets, FleetOrders orders) {
        this(fleets, orders, List.of());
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
        long at = event.getAtGameSeconds();
        fleets.findById(event.getRefId())
                .filter(f -> f.moving() && f.getLegEndAtGameSeconds() == at)
                .ifPresent(f -> {
                    if (!f.routeIds().isEmpty()
                            && interceptions.stream().anyMatch(i -> i.intercepts(game, f, f.getNextSystem(), at))) {
                        f.setRouteIds(List.of());
                    }
                    orders.arrive(game, f, at);
                });
    }
}
