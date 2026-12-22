package com.microgames.fallenempire.fleet;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.diplomacy.Diplomacy;
import com.microgames.fallenempire.fleet.rules.FleetStance;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.map.StarSystem;
import com.microgames.fallenempire.map.StarSystemRepository;

/**
 * Órdenes de flota desde la pantalla de flotas, con la partida bloqueada (el tic no puede mover la flota a la vez).
 * Mover solo con la partida en curso: antes, el reloj está parado.
 */
@Service
public class FleetService {

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final MapFleetRepository fleets;
    private final FleetOrders orders;
    private final Colonization colonization;
    private final StarSystemRepository systems;
    private final Diplomacy diplomacy;

    /** Sin derecho de paso solo se atraviesan los sistemas que controla otro jugador (paso 11). */
    static final String NO_PASSAGE = "Sin derecho de paso no puedes detenerte en un sistema que controla otro jugador.";

    public FleetService(GameRepository games, GamePlayerRepository players, MapFleetRepository fleets,
                        FleetOrders orders, Colonization colonization, StarSystemRepository systems,
                        Diplomacy diplomacy) {
        this.systems = systems;
        this.diplomacy = diplomacy;
        this.colonization = colonization;
        this.games = games;
        this.players = players;
        this.fleets = fleets;
        this.orders = orders;
    }

    @Transactional
    public List<String> move(long gameId, long userId, long fleetId, long targetId) {
        return act(gameId, userId, fleetId, true, free((game, player, fleet) -> {
            if (fleet.isEngaged()) {
                return orders.orderRetreat(game, player, fleet, targetId);
            }
            long now = game.currentGameSeconds(Instant.now());
            Optional<StarSystem> target = systems.findById(targetId);
            if (target.isPresent() && !diplomacy.relations(gameId, now).mayStop(player.getId(),
                    target.get().getControllerId())) {
                return List.of(NO_PASSAGE);
            }
            return orders.move(game, player, fleet, targetId, now);
        }));
    }

    @Transactional
    public List<String> stop(long gameId, long userId, long fleetId) {
        return act(gameId, userId, fleetId, false, free((game, player, fleet) -> orders.stop(player, fleet)));
    }

    @Transactional
    public List<String> split(long gameId, long userId, long fleetId, Map<String, Integer> take, String name) {
        return act(gameId, userId, fleetId, false,
                loose((game, player, fleet) -> orders.split(game, player, fleet, take, name)));
    }

    @Transactional
    public List<String> merge(long gameId, long userId, long fleetId, long otherId) {
        Optional<MapFleet> other = fleets.findById(otherId).filter(f -> f.getGame().getId().equals(gameId));
        if (other.isEmpty()) {
            return List.of("Esa flota no existe.");
        }
        if (other.get().busy()) {
            return List.of(BUSY);
        }
        if (other.get().isEngaged()) {
            return List.of(ENGAGED);
        }
        return act(gameId, userId, fleetId, false,
                loose((game, player, fleet) -> orders.merge(player, fleet, other.get())));
    }

    @Transactional
    public List<String> stance(long gameId, long userId, long fleetId, String stance) {
        Optional<FleetStance> s = java.util.Arrays.stream(FleetStance.values())
                .filter(x -> x.name().equals(stance)).findFirst();
        if (s.isEmpty()) {
            return List.of("Esa postura no existe.");
        }
        return act(gameId, userId, fleetId, false, (game, player, fleet) -> orders.stance(player, fleet, s.get()));
    }

    @Transactional
    public List<String> colonize(long gameId, long userId, long fleetId, long planetId) {
        return act(gameId, userId, fleetId, true, (game, player, fleet) -> fleet.busy() ? List.of(BUSY)
                : colonization.colonize(game, player, fleet, planetId,
                game.currentGameSeconds(java.time.Instant.now())));
    }

    @Transactional
    public List<String> rename(long gameId, long userId, long fleetId, String name) {
        return act(gameId, userId, fleetId, false, (game, player, fleet) -> {
            if (!fleet.getOwner().getId().equals(player.getId())) {
                return List.of("No es tu flota.");
            }
            fleet.setName(name);
            return List.of();
        });
    }

    private interface Action {
        List<String> run(Game game, GamePlayer player, MapFleet fleet);
    }

    static final String BUSY = "Esa flota cumple una orden logística: quítala de la orden para darle órdenes.";

    static final String ENGAGED = "Esa flota está trabada en combate: no se divide ni se une hasta que salga de él.";

    /** La acción solo con la flota libre (sin tarea). */
    private static Action free(Action action) {
        return (game, player, fleet) -> fleet.busy() ? List.of(BUSY) : action.run(game, player, fleet);
    }

    /** La acción solo con la flota libre y fuera de combate. */
    private static Action loose(Action action) {
        return free((game, player, fleet) -> fleet.isEngaged() ? List.of(ENGAGED) : action.run(game, player, fleet));
    }

    private List<String> act(long gameId, long userId, long fleetId, boolean needsClock, Action action) {
        Optional<Game> game = games.findByIdForUpdate(gameId);
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        if (game.isEmpty() || player.isEmpty()) {
            return List.of("No participas en esa partida.");
        }
        if (needsClock && game.get().getStatus() != GameStatus.RUNNING) {
            return List.of("Las flotas se mueven cuando empiece la partida.");
        }
        Optional<MapFleet> fleet = fleets.findById(fleetId).filter(f -> f.getGame().getId().equals(gameId));
        if (fleet.isEmpty()) {
            return List.of("Esa flota no existe.");
        }
        return action.run(game.get(), player.get(), fleet.get());
    }
}