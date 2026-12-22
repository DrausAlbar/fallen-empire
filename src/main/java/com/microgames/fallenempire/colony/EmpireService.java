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
 * Imperios de una partida de colonias (docs/plan-colonias.md 2.1–2.3): elegir sector inicial con la partida bloqueada
 * (dos jugadores no pueden quedarse el mismo), empezarla cuando todas las plazas tienen imperio y repartir los
 * sectores que falten al empezar.
 */
@Service
public class EmpireService {

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final EmpireRepository empires;
    private final EmpireFounding founding;

    public EmpireService(GameRepository games, GamePlayerRepository players, EmpireRepository empires,
                         EmpireFounding founding) {
        this.games = games;
        this.players = players;
        this.empires = empires;
        this.founding = founding;
    }

    /** El jugador elige su sector inicial. Devuelve los errores (vacío = hecho). */
    @Transactional
    public List<String> chooseSector(long gameId, long userId, long sectorId) {
        Game game = games.findByIdForUpdate(gameId).orElse(null);
        if (game == null) {
            return List.of("La partida no existe.");
        }
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        List<String> errors = chooseProblems(game, player);
        if (!errors.isEmpty()) {
            return errors;
        }
        Instant now = Instant.now();
        errors = founding.choose(game, player.get(), sectorId, now);
        if (errors.isEmpty()) {
            startIfFull(game, now);
        }
        return errors;
    }

    static List<String> chooseProblems(Game game, Optional<GamePlayer> player) {
        if (!game.getColony().hasMap()) {
            return List.of("Esta partida no tiene mapa.");
        }
        if (game.getStatus() == GameStatus.FINISHED) {
            return List.of("La partida ya ha terminado.");
        }
        if (player.isEmpty()) {
            return List.of("No participas en esa partida.");
        }
        return List.of();
    }

    /** Arranque por cupo (2.3): si todas las plazas tienen imperio, la partida empieza ya. */
    void startIfFull(Game game, Instant now) {
        if (game.getStatus() == GameStatus.LOBBY && empires.countByGameId(game.getId()) >= game.getMaxPlayers()) {
            game.start(now);
        }
    }

    /**
     * Al empezar una partida de colonias por fecha: los jugadores sin sector reciben uno libre. Quien llama ya tiene
     * la partida en su transacción. Devuelve cuántos imperios ha creado.
     */
    @Transactional
    public int assignRemaining(Game game, Instant now) {
        return game.getColony().hasMap() ? founding.assignRemaining(game, now) : 0;
    }
}
