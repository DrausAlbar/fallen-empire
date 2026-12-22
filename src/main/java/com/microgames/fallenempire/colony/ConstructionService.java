package com.microgames.fallenempire.colony;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;

/**
 * Encargar y cancelar obras desde la pantalla de colonia, con la partida bloqueada (el tic no puede terminar la obra a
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

    /**
     * Reparto de la producción de un edificio entre sus recetas, en porcentajes (se normalizan al producir; todo a 0
     * vuelve al reparto a partes iguales). Se puede cambiar en cualquier momento.
     */
    @Transactional
    public List<String> allocate(long gameId, long userId, long colonyId, long buildingId,
                                 java.util.Map<String, Integer> percents) {
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        Optional<ColonyBuilding> b = buildings.findById(buildingId)
                .filter(x -> x.getColony().getId() == colonyId && x.getColony().getGame().getId() == gameId);
        if (player.isEmpty() || b.isEmpty() || !b.get().getColony().getOwner().getId().equals(player.get().getId())) {
            return List.of("Ese edificio no es tuyo.");
        }
        ColonyEconomy.Catalog catalog = economy.catalog();
        var type = catalog.types().get(b.get().getTypeCode());
        if (type == null || type.getProductionBuilding() == null || type.getProductionBuilding().isEmpty()) {
            return List.of("Ese edificio no produce.");
        }
        java.util.Set<String> codes = new java.util.HashSet<>();
        catalog.lines(type.getProductionBuilding()).forEach(l -> codes.add(l.code()));
        java.util.Map<String, Double> values = new java.util.LinkedHashMap<>();
        for (var e : percents.entrySet()) {
            if (!codes.contains(e.getKey())) {
                return List.of("Esa receta no es de este edificio.");
            }
            if (e.getValue() < 0 || e.getValue() > 100) {
                return List.of("Cada parte va de 0 a 100.");
            }
            values.put(e.getKey(), e.getValue().doubleValue());
        }
        b.get().setAllocation(com.microgames.fallenempire.colony.rules.Shares.format(values));
        return List.of();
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