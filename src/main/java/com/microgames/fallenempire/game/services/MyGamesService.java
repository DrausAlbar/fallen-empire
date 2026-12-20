package com.microgames.fallenempire.game.services;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStatus;
import com.microgames.fallenempire.battle.repository.BattleRepository;
import com.microgames.fallenempire.battle.repository.BattleSideRepository;
import com.microgames.fallenempire.battle.services.BattleService;
import com.microgames.fallenempire.game.dto.MyGame;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;

/**
 * "Tus partidas" del inicio: las partidas por empezar o en curso en las que juega el usuario y, en cada una, su
 * batalla en curso (si la tiene), para ir a ella directamente.
 */
@Service
public class MyGamesService {

    /** Partidas que salen: las que aún no han terminado. */
    static final Set<GameStatus> CURRENT = Set.of(GameStatus.LOBBY, GameStatus.RUNNING);

    /** Primero las que tienen una batalla esperándole, luego las que tienen batalla y después las más nuevas. */
    static final Comparator<MyGame> ORDER = Comparator
            .comparing((MyGame g) -> !(g.hasActiveBattle() && g.battle().waitingForYou()))
            .thenComparing(g -> !g.hasActiveBattle())
            .thenComparing(MyGame::id, Comparator.reverseOrder());

    private final GameRepository games;
    private final GamePlayerRepository gamePlayers;
    private final BattleRepository battles;
    private final BattleSideRepository battleSides;

    public MyGamesService(GameRepository games, GamePlayerRepository gamePlayers, BattleRepository battles,
                          BattleSideRepository battleSides) {
        this.games = games;
        this.gamePlayers = gamePlayers;
        this.battles = battles;
        this.battleSides = battleSides;
    }

    @Transactional(readOnly = true)
    public List<MyGame> current(Long userId) {
        if (userId == null) {
            return List.of();
        }
        List<Game> mine = games.findAllById(gamePlayers.findGameIdsByUserId(userId)).stream()
                .filter(g -> CURRENT.contains(g.getStatus()))
                .toList();
        if (mine.isEmpty()) {
            return List.of();
        }
        Map<Long, Long> counts = playerCounts(mine);
        ZoneId zone = ZoneId.systemDefault();
        return mine.stream()
                .map(g -> new MyGame(g.getId(), g.getName(), g.getGameType().getName(), g.getStatus(),
                        counts.getOrDefault(g.getId(), 0L), g.getMaxPlayers(),
                        LocalDateTime.ofInstant(g.getStartsAt(), zone), activeBattle(g.getId(), userId).orElse(null)))
                .sorted(ORDER)
                .toList();
    }

    private Map<Long, Long> playerCounts(List<Game> mine) {
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : gamePlayers.countPlayersByGameIds(mine.stream().map(Game::getId).toList())) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        return counts;
    }

    /** La batalla en curso de la partida en la que el usuario tiene un bando (la más reciente, si hubiera varias). */
    private Optional<MyGame.ActiveBattle> activeBattle(Long gameId, Long userId) {
        return battles.findByGameIdAndStatus(gameId, BattleStatus.ACTIVE).stream()
                .sorted(Comparator.comparing(Battle::getId, Comparator.reverseOrder()))
                .map(b -> toActive(b.getName(), battleSides.findByBattleId(b.getId()), userId))
                .flatMap(Optional::stream)
                .findFirst();
    }

    /** La batalla vista por el usuario; vacío si no tiene bando en ella. */
    static Optional<MyGame.ActiveBattle> toActive(String battleName, List<BattleSide> sides, Long userId) {
        return sides.stream()
                .filter(s -> userId.equals(s.getUserId()))
                .findFirst()
                .map(mine -> new MyGame.ActiveBattle(battleName, BattleService.waitingStart(sides), mine.isReady()));
    }
}
