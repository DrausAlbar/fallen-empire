package com.microgames.fallenempire.colony;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.rules.PopulationRules;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.PlanetRepository;

/**
 * Colonia lunar (paso 9.1, P10c): se construye en el distrito orbital de la colonia de un planeta y, al terminar,
 * funda la subcolonia de su luna libre, que se ve como una sección de ese planeta. Sin nave colonia.
 */
@Component
public class MoonColonyEffect implements ConstructionEffect {

    public static final String IS_MOON = "Una colonia lunar no puede fundar otra.";
    public static final String NO_MOON = "El planeta no tiene una luna libre.";

    private final PlanetRepository planets;
    private final ColonyRepository colonies;
    private final EmpireLog log;
    private final ColonyStart start;

    public MoonColonyEffect(PlanetRepository planets, ColonyRepository colonies, EmpireLog log, ColonyStart start) {
        this.planets = planets;
        this.colonies = colonies;
        this.log = log;
        this.start = start;
    }

    @Override
    public ConstructionKind kind() {
        return ConstructionKind.MOON_COLONY;
    }

    @Override
    public String problem(Colony colony) {
        if (colony.getParent() != null) {
            return IS_MOON;
        }
        return freeMoon(colony).isPresent() ? null : NO_MOON;
    }

    @Override
    public void complete(Game game, Colony colony, long at) {
        Optional<Planet> moon = colony.getParent() == null ? freeMoon(colony) : Optional.empty();
        if (moon.isEmpty()) {
            log.add(game, colony.getOwner(), at, LogKind.REPORT, "Colonia lunar sin luna en " + colony.getName(),
                    "La luna ya no está libre: no se funda la subcolonia.");
            return;
        }
        Colony sub = colonies.save(new Colony(game, colony.getOwner(), moon.get(), colony, moon.get().getName(), at));
        sub.setPopulation(PopulationRules.founders(PopulationRules.START_POPULATION, moon.get().isHabitable()));
        start.found(sub);
        log.add(game, colony.getOwner(), at, LogKind.REPORT, "Nueva subcolonia: " + sub.getName(),
                "La colonia lunar de " + colony.getName() + " funda la subcolonia de su luna.");
    }

    private Optional<Planet> freeMoon(Colony colony) {
        Long planet = colony.getPlanet().getId();
        return planets.findBySystemIdOrderById(colony.getPlanet().getSystem().getId()).stream()
                .filter(p -> p.getParent() != null && p.getParent().getId().equals(planet))
                .filter(p -> colonies.findByPlanetId(p.getId()).isEmpty())
                .findFirst();
    }
}