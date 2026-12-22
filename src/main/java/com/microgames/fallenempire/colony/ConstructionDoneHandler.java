package com.microgames.fallenempire.colony;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.game.engine.GameEvent;
import com.microgames.fallenempire.game.engine.GameEventHandler;
import com.microgames.fallenempire.game.entities.Game;

/**
 * Fin de una obra. Si la obra ya no existe (se canceló) o no termina en ese instante, el evento no hace nada.
 */
@Component
public class ConstructionDoneHandler implements GameEventHandler {

    private final ColonyConstructionRepository constructions;
    private final ConstructionOrders orders;

    public ConstructionDoneHandler(ColonyConstructionRepository constructions, ConstructionOrders orders) {
        this.constructions = constructions;
        this.orders = orders;
    }

    @Override
    public String type() {
        return ConstructionOrders.DONE_EVENT;
    }

    @Override
    public void handle(Game game, GameEvent event) {
        if (event.getRefId() == null) {
            return;
        }
        constructions.findById(event.getRefId())
                .filter(c -> c.running() && c.getEndsAtGameSeconds() == event.getAtGameSeconds())
                .ifPresent(c -> orders.complete(game, c, event.getAtGameSeconds()));
    }
}