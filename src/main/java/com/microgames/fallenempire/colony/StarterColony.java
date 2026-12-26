package com.microgames.fallenempire.colony;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.rules.PopulationRules;
import com.microgames.fallenempire.game.entities.Game;

/**
 * Al nacer un imperio, su colonia natal recibe su población, un almacén con lo justo para empezar y sus primeros
 * edificios ({@link ColonyStart#home}: centro de gobierno y extractores).
 */
@Component
public class StarterColony implements EmpireFoundedListener {

    private final ColonyRepository colonies;
    private final ColonyStocks stocks;
    private final ColonyStart start;

    public StarterColony(ColonyRepository colonies, ColonyStocks stocks, ColonyStart start) {
        this.colonies = colonies;
        this.stocks = stocks;
        this.start = start;
    }

    /** Un límite amplio para el agua, los alimentos y el metal; lo que producen sus edificios empieza con su depósito. */
    public static void limits(ColonyStore store) {
        PopulationRules.startStock().keySet()
                .forEach(code -> store.ledger().increase(code, PopulationRules.START_LIMIT));
    }

    /** Esos límites y sus existencias, en el almacén (la reserva se llena con lo que produzca). */
    private static void fill(ColonyStore store) {
        limits(store);
        PopulationRules.startStock().forEach(store.ledger()::shelve);
    }

    @Override
    public void founded(Game game, Empire empire, long atGameSeconds) {
        colonies.findByPlanetId(empire.getHomePlanet().getId()).ifPresent(c -> {
            c.setPopulation(PopulationRules.START_POPULATION);
            start.home(c);
            fill(stocks.open(c));
        });
    }
}