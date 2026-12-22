package com.microgames.fallenempire.logistics;

import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;

/** Crear, cambiar, pausar y borrar órdenes logísticas desde su pantalla, con la partida bloqueada. */
@Service
public class LogisticsService {

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final LogisticsOrderRepository orders;
    private final LogisticsOrders logistics;

    public LogisticsService(GameRepository games, GamePlayerRepository players, LogisticsOrderRepository orders,
                            LogisticsOrders logistics) {
        this.games = games;
        this.players = players;
        this.orders = orders;
        this.logistics = logistics;
    }

    @Transactional
    public List<String> create(long gameId, long userId, LogisticsOrders.Form form) {
        Optional<Game> game = games.findByIdForUpdate(gameId);
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        if (game.isEmpty() || player.isEmpty()) {
            return List.of("No participas en esa partida.");
        }
        return logistics.create(game.get(), player.get(), form);
    }

    @Transactional
    public List<String> update(long gameId, long userId, long orderId, double perCycle, double keep, int priority) {
        return act(gameId, userId, orderId, (player, o) -> logistics.update(player, o, perCycle, keep, priority));
    }

    @Transactional
    public List<String> pause(long gameId, long userId, long orderId, boolean paused) {
        return act(gameId, userId, orderId, (player, o) -> logistics.pause(player, o, paused));
    }

    @Transactional
    public List<String> delete(long gameId, long userId, long orderId) {
        return act(gameId, userId, orderId, logistics::delete);
    }

    private List<String> act(long gameId, long userId, long orderId,
                             BiFunction<GamePlayer, LogisticsOrder, List<String>> action) {
        Optional<Game> game = games.findByIdForUpdate(gameId);
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        if (game.isEmpty() || player.isEmpty()) {
            return List.of("No participas en esa partida.");
        }
        Optional<LogisticsOrder> o = orders.findById(orderId).filter(x -> x.getGame().getId().equals(gameId));
        if (o.isEmpty()) {
            return List.of("Esa orden no existe.");
        }
        return action.apply(player.get(), o.get());
    }
}