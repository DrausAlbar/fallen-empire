package com.microgames.fallenempire.fleet;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireFoundedListener;
import com.microgames.fallenempire.fleet.rules.InitialFleet;
import com.microgames.fallenempire.game.entities.Game;

/** Al nacer un imperio, su flota inicial en el sistema del planeta natal (docs/plan-colonias.md 5.3). */
@Component
public class InitialFleetFounder implements EmpireFoundedListener {

    private final FleetOrders orders;

    public InitialFleetFounder(FleetOrders orders) {
        this.orders = orders;
    }

    @Override
    public void founded(Game game, Empire empire, long atGameSeconds) {
        orders.create(game, empire.getPlayer(), empire.getHomePlanet().getSystem(), InitialFleet.NAME,
                InitialFleet.ships());
    }
}