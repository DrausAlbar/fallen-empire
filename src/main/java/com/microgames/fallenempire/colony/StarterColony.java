package com.microgames.fallenempire.colony;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.rules.PopulationRules;
import com.microgames.fallenempire.game.entities.Game;

/** Al nacer un imperio, su colonia natal recibe su población y un almacén con lo justo para empezar. */
@Component
public class StarterColony implements EmpireFoundedListener {

    private final ColonyRepository colonies;
    private final ColonyStocks stocks;

    public StarterColony(ColonyRepository colonies, ColonyStocks stocks) {
        this.colonies = colonies;
        this.stocks = stocks;
    }

    @Override
    public void founded(Game game, Empire empire, long atGameSeconds) {
        colonies.findByPlanetId(empire.getHomePlanet().getId()).ifPresent(c -> {
            c.setPopulation(PopulationRules.START_POPULATION);
            PopulationRules.startStock().forEach((code, amount) -> stocks.add(c, code, amount));
        });
    }
}