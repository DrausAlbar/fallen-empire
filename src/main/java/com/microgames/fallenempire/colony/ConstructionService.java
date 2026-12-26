package com.microgames.fallenempire.colony;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.rules.DistrictBonus;
import com.microgames.fallenempire.colony.rules.SpecializationRules;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;

/**
 * Encargar y cancelar obras y demoliciones desde la pantalla de colonia, con la partida bloqueada (el tic no puede terminar la obra a
 * la vez). Solo con la partida en curso: antes, el reloj está parado.
 */
@Service
public class ConstructionService {

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final ColonyRepository colonies;
    private final ColonyConstructionRepository constructions;
    private final ConstructionOrders orders;
    private final ColonyBuildingRepository buildings;
    private final ColonyEconomy economy;

    public ConstructionService(GameRepository games, GamePlayerRepository players, ColonyRepository colonies,
                               ColonyConstructionRepository constructions, ConstructionOrders orders,
                               ColonyBuildingRepository buildings, ColonyEconomy economy) {
        this.buildings = buildings;
        this.economy = economy;
        this.games = games;
        this.players = players;
        this.colonies = colonies;
        this.constructions = constructions;
        this.orders = orders;
    }

    @Transactional
    public List<String> order(long gameId, long userId, long colonyId, int position, int slot, String typeCode) {
        Optional<Game> game = games.findByIdForUpdate(gameId);
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        Optional<Colony> colony = colonies.findById(colonyId).filter(c -> c.getGame().getId().equals(gameId));
        List<String> problems = problems(game, player, colony.isPresent());
        if (!problems.isEmpty()) {
            return problems;
        }
        long now = game.get().currentGameSeconds(Instant.now());
        return orders.order(game.get(), player.get(), colony.get(), position, slot, typeCode, now);
    }

    @Transactional
    public List<String> cancel(long gameId, long userId, long constructionId) {
        Optional<Game> game = games.findByIdForUpdate(gameId);
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        Optional<ColonyConstruction> c = constructions.findById(constructionId)
                .filter(x -> x.getColony().getGame().getId().equals(gameId));
        List<String> problems = problems(game, player, c.isPresent());
        if (!problems.isEmpty()) {
            return problems;
        }
        return orders.cancel(game.get(), player.get(), c.get(), game.get().currentGameSeconds(Instant.now()));
    }

    /** Encarga demoler el último nivel de un edificio de esa colonia. */
    @Transactional
    public List<String> demolish(long gameId, long userId, long colonyId, long buildingId) {
        Optional<Game> game = games.findByIdForUpdate(gameId);
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        Optional<ColonyBuilding> found = building(gameId, colonyId, buildingId);
        List<String> problems = problems(game, player, found.isPresent());
        if (!problems.isEmpty()) {
            return problems;
        }
        return orders.demolish(game.get(), player.get(), found.get(), game.get().currentGameSeconds(Instant.now()));
    }

    private Optional<ColonyBuilding> building(long gameId, long colonyId, long buildingId) {
        return buildings.findById(buildingId)
                .filter(x -> x.getColony().getId() == colonyId && x.getColony().getGame().getId() == gameId);
    }

    /**
     * Elige la receta en la que se especializa un edificio ({@link SpecializationRules}) o, en un gobierno de distrito, la
     * especialización de su distrito ({@link DistrictBonus}): la primera vez, gratis en un edificio y con
     * coste en un distrito; cambiarla cuesta créditos (y tiempo, en el distrito). Con la partida bloqueada, porque paga.
     */
    @Transactional
    public List<String> specialize(long gameId, long userId, long colonyId, long buildingId, String choice) {
        Optional<Game> game = games.findByIdForUpdate(gameId);
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        Optional<ColonyBuilding> found = building(gameId, colonyId, buildingId);
        List<String> problems = problems(game, player, found.isPresent());
        if (!problems.isEmpty()) {
            return problems;
        }
        ColonyBuilding b = found.get();
        if (!b.getColony().getOwner().getId().equals(player.get().getId())) {
            return List.of("Ese edificio no es tuyo.");
        }
        ColonyEconomy.Catalog catalog = economy.catalog();
        ConstructionType t = catalog.types().get(b.getTypeCode());
        return t != null && t.getKind() == ConstructionKind.DISTRICT_OFFICE
                ? orders.specializeDistrict(game.get(), player.get(), b, t, choice,
                        game.get().currentGameSeconds(Instant.now()))
                : orders.specialize(player.get(), b, catalog, choice);
    }

    static List<String> problems(Optional<Game> game, Optional<GamePlayer> player, boolean found) {
        if (game.isEmpty() || player.isEmpty()) {
            return List.of("No participas en esa partida.");
        }
        if (game.get().getStatus() != GameStatus.RUNNING) {
            return List.of("Las obras empiezan cuando empiece la partida.");
        }
        if (!found) {
            return List.of("No existe.");
        }
        return List.of();
    }
}