package com.microgames.fallenempire.factions;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Colony;
import com.microgames.fallenempire.colony.ColonyRepository;
import com.microgames.fallenempire.factions.rules.TradeKind;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;

/**
 * Comprar y vender desde la página de comercio de una colonia, con la partida bloqueada: el tic no puede mover a la vez
 * el almacén ni los créditos, y dos clics seguidos no ocupan más rutas de las que hay. Solo con la partida en curso.
 */
@Service
public class TradeRouteService {

    static final String NOT_RUNNING = "El comercio empieza cuando empiece la partida.";

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final ColonyRepository colonies;
    private final TradeRouteOrders orders;

    public TradeRouteService(GameRepository games, GamePlayerRepository players, ColonyRepository colonies,
                             TradeRouteOrders orders) {
        this.games = games;
        this.players = players;
        this.colonies = colonies;
        this.orders = orders;
    }

    @Transactional
    public List<String> order(long gameId, long userId, long colonyId, TradeKind kind, String resourceCode,
                              int amount) {
        Optional<Game> game = games.findByIdForUpdate(gameId);
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        if (game.isEmpty() || player.isEmpty()) {
            return List.of(TradeRouteOrders.NO_EMPIRE);
        }
        if (game.get().getStatus() != GameStatus.RUNNING) {
            return List.of(NOT_RUNNING);
        }
        Optional<Colony> colony = colonies.findById(colonyId).filter(c -> c.getGame().getId().equals(gameId));
        if (colony.isEmpty()) {
            return List.of(TradeRouteOrders.NOT_YOURS);
        }
        return orders.order(game.get(), player.get(), colony.get(), kind, resourceCode, amount,
                game.get().currentGameSeconds(Instant.now()));
    }
}
