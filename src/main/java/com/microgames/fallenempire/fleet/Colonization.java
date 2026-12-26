package com.microgames.fallenempire.fleet;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.colony.ColonyStart;
import com.microgames.fallenempire.colony.ColonyStocks;
import com.microgames.fallenempire.colony.ColonyStore;
import com.microgames.fallenempire.colony.StarterColony;
import com.microgames.fallenempire.colony.rules.BuildCosts;
import com.microgames.fallenempire.fleet.rules.ColonizationRules;
import com.microgames.fallenempire.game.engine.EmpireLog;
import com.microgames.fallenempire.game.engine.LogKind;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.map.Planet;
import com.microgames.fallenempire.map.PlanetRepository;
import com.microgames.fallenempire.map.catalog.SectorRole;

/**
 * Colonizar (paso 9.1, {@link ColonizationRules}), con la partida ya bloqueada por quien llama: gasta una nave colonia
 * de la flota (si se queda sin naves, la flota desaparece) y funda la colonia con sus colonos y algo de metal.
 */
@Component
public class Colonization {

    private final MapFleetRepository fleets;
    private final MapFleetShipRepository ships;
    private final PlanetRepository planets;
    private final ColonyRepository colonies;
    private final EmpireLog log;
    private final ColonyStart start;
    private final ColonyStocks stocks;

    public Colonization(MapFleetRepository fleets, MapFleetShipRepository ships, PlanetRepository planets,
                        ColonyRepository colonies, EmpireLog log, ColonyStart start,
                        ColonyStocks stocks) {
        this.stocks = stocks;
        this.start = start;
        this.fleets = fleets;
        this.ships = ships;
        this.planets = planets;
        this.colonies = colonies;
        this.log = log;
    }

    /** Planetas de su sistema donde la flota podría colonizar ahora (vacío si no lleva nave colonia). */
    public List<Planet> targets(MapFleet fleet) {
        if (fleet.moving() || fleet.isEngaged() || !hasColonyShip(fleet)) {
            return List.of();
        }
        return planets.findBySystemIdOrderById(fleet.getSystem().getId()).stream()
                .filter(p -> problems(fleet, p).isEmpty()).toList();
    }

    public List<String> colonize(Game game, GamePlayer player, MapFleet fleet, long planetId, long now) {
        if (!fleet.getOwner().getId().equals(player.getId())) {
            return List.of("No es tu flota.");
        }
        Optional<Planet> planet = planets.findById(planetId);
        if (planet.isEmpty()) {
            return List.of("Ese planeta no existe.");
        }
        List<String> problems = problems(fleet, planet.get());
        if (!problems.isEmpty()) {
            return problems;
        }
        MapFleetShip ship = ships.findByFleetIdAndClassCode(fleet.getId(), ColonizationRules.COLONY_SHIP).orElseThrow();
        if (ship.getCount() > 1) {
            ship.setCount(ship.getCount() - 1);
        } else {
            ships.delete(ship);
        }
        Planet p = planet.get();
        Colony colony = colonies.save(new Colony(game, player, p, null, p.getName(), now));
        colony.setPopulation(ColonizationRules.settlers(p.isHabitable()));
        start.found(colony);
        ColonyStore store = stocks.open(colony);
        StarterColony.limits(store);
        store.ledger().shelve(BuildCosts.METAL, ColonizationRules.START_METAL);
        String fleetName = fleet.getName();
        if (ships.findByFleetIdOrderByClassCode(fleet.getId()).isEmpty()) {
            fleets.delete(fleet);
        }
        log.add(game, player, now, LogKind.REPORT, "Nueva colonia: " + colony.getName(),
                fleetName + " funda la colonia en " + p.getName() + " (sistema " + p.getSystem().getName()
                        + "). Su distrito orbital es la base del planeta.");
        return List.of();
    }

    private List<String> problems(MapFleet fleet, Planet p) {
        SectorRole role = p.getSystem().getSector().getRole();
        return ColonizationRules.problems(fleet.moving(), fleet.isEngaged(), hasColonyShip(fleet),
                p.getSystem().getId().equals(fleet.getSystem().getId()), p.isMoon(),
                colonies.findByPlanetId(p.getId()).isPresent(), p.isHome(),
                role == SectorRole.IMPERIAL_CORE || role == SectorRole.FACTION_ZONE);
    }

    private boolean hasColonyShip(MapFleet fleet) {
        return ships.findByFleetIdAndClassCode(fleet.getId(), ColonizationRules.COLONY_SHIP)
                .filter(s -> s.getCount() > 0).isPresent();
    }
}