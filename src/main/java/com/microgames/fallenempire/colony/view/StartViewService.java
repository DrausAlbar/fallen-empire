package com.microgames.fallenempire.colony.view;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireFounding;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;

/** Elección del sector inicial en la pantalla del mapa (docs/plan-colonias.md 2.2). */
@Service
public class StartViewService {

    private final GameRepository games;
    private final GamePlayerRepository players;
    private final EmpireRepository empires;
    private final EmpireFounding founding;

    public StartViewService(GameRepository games, GamePlayerRepository players, EmpireRepository empires,
                            EmpireFounding founding) {
        this.games = games;
        this.players = players;
        this.empires = empires;
        this.founding = founding;
    }

    /** La elección de sector de un jugador, o vacío si no juega en la partida o no tiene mapa. */
    @Transactional(readOnly = true)
    public Optional<StartViews.StartChoice> startChoice(long gameId, long userId) {
        Optional<Game> game = games.findById(gameId).filter(g -> g.getColony().hasMap());
        Optional<GamePlayer> player = players.findByGameIdAndUserId(gameId, userId);
        if (game.isEmpty() || player.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(choice(game.get(), empires.findByPlayerId(player.get().getId())));
    }

    /** La elección vista por un jugador con ese imperio (vacío = aún no tiene). */
    public StartViews.StartChoice choice(Game game, Optional<Empire> empire) {
        Set<Long> taken = founding.taken(game);
        List<StartViews.StartOption> options = founding.startSectors(game).stream()
                .map(s -> new StartViews.StartOption(s.getId(), s.getName(), !taken.contains(s.getId()))).toList();
        boolean must = empire.isEmpty() && game.getStatus() != GameStatus.FINISHED;
        return new StartViews.StartChoice(must, options,
                empire.map(e -> e.getHomeSector().getName()).orElse(null),
                empire.map(e -> e.getHomePlanet().getName()).orElse(null),
                empire.map(e -> e.getHomePlanet().getSystem().getId()).orElse(0L));
    }
}