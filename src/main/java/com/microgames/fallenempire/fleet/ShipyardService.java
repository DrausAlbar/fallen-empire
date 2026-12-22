package com.microgames.fallenempire.fleet;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;

/**
 * Encargar y cancelar naves desde la pantalla de colonia, con la partida bloqueada (el tic no puede terminar una nave a
 * la vez). Solo con la partida en curso.
 */
@Service
public class ShipyardService {

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final ColonyRepository colonies;
    private final ShipOrderRepository orders;
    private final ShipyardOrders shipyards;

    public ShipyardService(GameRepository games, GamePlayerRepository players, ColonyRepository colonies,
                           ShipOrderRepository orders, ShipyardOrders shipyards) {
        this.games = games;
        this.players = players;
        this.colonies = colonies;
        this.orders = orders;
        this.shipyards = shipyards;
    }

    @Transactional
    public List<String> order(long gameId, long userId, long colonyId, String classCode, int quantity) {
        Optional<Game> game = games.findByIdForUpdate(gameId);
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        Optional<Colony> colony = colonies.findById(colonyId).filter(c -> c.getGame().getId().equals(gameId));
        List<String> problems = problems(game, player, colony.isPresent());
        if (!problems.isEmpty()) {
            return problems;
        }
        long now = game.get().currentGameSeconds(Instant.now());
        return shipyards.order(game.get(), player.get(), colony.get(), classCode, quantity, now);
    }

    @Transactional
    public List<String> cancel(long gameId, long userId, long orderId) {
        Optional<Game> game = games.findByIdForUpdate(gameId);
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        Optional<ShipOrder> o = orders.findById(orderId).filter(x -> x.getGame().getId().equals(gameId));
        List<String> problems = problems(game, player, o.isPresent());
        if (!problems.isEmpty()) {
            return problems;
        }
        return shipyards.cancel(game.get(), player.get(), o.get(), game.get().currentGameSeconds(Instant.now()));
    }

    static List<String> problems(Optional<Game> game, Optional<GamePlayer> player, boolean found) {
        if (game.isEmpty() || player.isEmpty()) {
            return List.of("No participas en esa partida.");
        }
        if (game.get().getStatus() != GameStatus.RUNNING) {
            return List.of("Los astilleros empiezan cuando empiece la partida.");
        }
        if (!found) {
            return List.of("No existe.");
        }
        return List.of();
    }
}