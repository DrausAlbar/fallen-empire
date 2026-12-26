package com.microgames.fallenempire.colony;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.rules.Shares;
import com.microgames.fallenempire.colony.rules.Workforce;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;

/**
 * Los grupos de trabajadores que fija el jugador en un edificio de su colonia ({@link Workforce}) y, si tiene varias
 * recetas, en cada una (colony.rules.RecipeCrews). El límite son los espacios de trabajo del edificio. Es gratis y se puede
 * cambiar en cualquier momento.
 */
@Service
public class WorkforceService {

    static final String NOT_YOURS = "Ese edificio no es tuyo.";

    private final GamePlayerRepository players;
    private final ColonyBuildingRepository buildings;
    private final ColonyEconomy economy;

    public WorkforceService(GamePlayerRepository players, ColonyBuildingRepository buildings, ColonyEconomy economy) {
        this.players = players;
        this.buildings = buildings;
        this.economy = economy;
    }

    /** Fija los grupos de un edificio, o lo deja en automático con {@code null}; devuelve los problemas. */
    @Transactional
    public List<String> assign(long gameId, long userId, long colonyId, long buildingId, Integer groups) {
        Optional<ColonyBuilding> found = own(gameId, userId, colonyId, buildingId);
        if (found.isEmpty()) {
            return List.of(NOT_YOURS);
        }
        ColonyBuilding b = found.get();
        if (groups == null) {
            b.setAllocation("");
        } else {
            String problem = problem(b, economy.catalog(), groups);
            if (problem != null) {
                return List.of(problem);
            }
        }
        b.setWantedWorkers(groups);
        buildings.save(b);
        return List.of();
    }

    /** Fija los grupos de cada receta de un edificio (las que falten, sin nadie); devuelve los problemas. */
    @Transactional
    public List<String> assignRecipes(long gameId, long userId, long colonyId, long buildingId,
                                      Map<String, Integer> groups) {
        Optional<ColonyBuilding> found = own(gameId, userId, colonyId, buildingId);
        if (found.isEmpty()) {
            return List.of(NOT_YOURS);
        }
        ColonyBuilding b = found.get();
        ColonyEconomy.Catalog catalog = economy.catalog();
        ConstructionType type = catalog.types().get(b.getTypeCode());
        Set<String> recipes = type == null ? Set.of() : catalog.lines(type.getProductionBuilding()).stream()
                .map(ColonyEconomy.Line::code).collect(Collectors.toSet());
        if (groups.isEmpty() || !recipes.containsAll(groups.keySet())) {
            return List.of("Esa receta no es de este edificio.");
        }
        int spaces = economy.posts(b.getColony(), catalog).stream().filter(p -> p.id() == buildingId)
                .mapToInt(Workforce.Post::spaces).findFirst().orElse(0);
        if (groups.values().stream().anyMatch(n -> n < 0 || n > spaces)) {
            return List.of("Cada receta admite de 0 a " + spaces + " grupos.");
        }
        int total = groups.values().stream().mapToInt(Integer::intValue).sum();
        String problem = problem(b, catalog, total);
        if (problem != null) {
            return List.of(problem);
        }
        Map<String, Double> written = new TreeMap<>();
        groups.forEach((code, n) -> written.put(code, n.doubleValue()));
        b.setAllocation(Shares.format(written));
        b.setWantedWorkers(total);
        buildings.save(b);
        return List.of();
    }

    private String problem(ColonyBuilding b, ColonyEconomy.Catalog catalog, int groups) {
        return Workforce.fixProblem(Workforce.groupsOf(b.getColony().getPopulation()),
                economy.posts(b.getColony(), catalog), b.getId(), groups);
    }

    /** El edificio, si es de una colonia de ese jugador en esa partida. */
    private Optional<ColonyBuilding> own(long gameId, long userId, long colonyId, long buildingId) {
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        return buildings.findById(buildingId).filter(b -> player.isPresent() && b.getColony().getId() == colonyId
                && b.getColony().getGame().getId() == gameId
                && b.getColony().getOwner().getId().equals(player.get().getId()));
    }
}
