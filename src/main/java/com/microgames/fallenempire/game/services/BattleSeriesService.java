package com.microgames.fallenempire.game.services;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStatus;
import com.microgames.fallenempire.battle.repository.BattleRepository;
import com.microgames.fallenempire.battle.repository.BattleSideRepository;
import com.microgames.fallenempire.battle.services.BattleService;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GamePlayer;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.player.PlayerStatsService;

/**
 * Pruebas de batalla: dos jugadores se enfrentan en batallas seguidas, siempre con la misma flota de prueba.
 * Cada victoria suma un punto (los empates no suman). Se juega al mejor de GameService.BATTLE_TEST_BEST_OF: la
 * partida termina cuando el rival ya no puede alcanzar al que va delante o al jugar la última batalla; con las mismas
 * victorias, en empate. En cuanto termina una batalla empieza la siguiente, alternando el atacante.
 * Lo llama el tic, con la partida ya bloqueada, después de resolver los turnos.
 */
@Service
public class BattleSeriesService {

    private final GamePlayerRepository players;
    private final BattleRepository battles;
    private final BattleSideRepository sides;
    private final BattleService battleService;
    private final PlayerStatsService stats;

    public BattleSeriesService(GamePlayerRepository players, BattleRepository battles, BattleSideRepository sides,
                               BattleService battleService, PlayerStatsService stats) {
        this.players = players;
        this.battles = battles;
        this.sides = sides;
        this.battleService = battleService;
        this.stats = stats;
    }

    @Transactional
    public void process(Game game, long gameSeconds, Instant now) {
        if (!GameService.isBattleTest(game)) {
            return;
        }
        List<GamePlayer> ps = players.findByGameIdOrderById(game.getId());

        // 1. Sumar las victorias de las batallas terminadas (una sola vez cada una), en el marcador de la partida y
        //    en el historial de los jugadores.
        for (Battle b : battles.findByGameIdAndStatus(game.getId(), BattleStatus.FINISHED)) {
            if (b.isScored()) {
                continue;
            }
            b.setScored(true);
            List<BattleSide> bs = sides.findByBattleId(b.getId());
            if (b.getWinnerRole() == null) {
                stats.recordBattleDraw(userOf(bs, 0), userOf(bs, 1));
                continue;
            }
            Long winnerUserId = bs.stream().filter(s -> s.getSideRole() == b.getWinnerRole())
                    .map(BattleSide::getUserId).findFirst().orElse(null);
            Long loserUserId = bs.stream().filter(s -> s.getSideRole() != b.getWinnerRole())
                    .map(BattleSide::getUserId).findFirst().orElse(null);
            stats.recordBattle(winnerUserId, loserUserId);
            ps.stream().filter(p -> p.getUserId().equals(winnerUserId)).findFirst()
                    .ifPresent(p -> p.setBattleWins(p.getBattleWins() + 1));
        }

        // 2. ¿Está decidida? Al mejor de N: termina cuando el que va detrás ya no puede alcanzarlo o se jugó la
        //    última batalla. Con las mismas victorias, empate.
        if (ps.size() >= 2) {
            int finished = (int) battles.findByGameIdAndStatus(game.getId(), BattleStatus.FINISHED).size();
            Long winnerUserId = seriesWinner(ps.get(0), ps.get(1), finished, GameService.BATTLE_TEST_BEST_OF);
            if (winnerUserId != null || finished >= GameService.BATTLE_TEST_BEST_OF) {
                game.setWinnerUserId(winnerUserId);
                game.finish(now);
                List<Long> userIds = ps.stream().map(GamePlayer::getUserId).toList();
                if (winnerUserId != null) {
                    stats.recordGame(winnerUserId, userIds);
                } else {
                    stats.recordGameDraw(userIds);
                }
                return;
            }
        }

        // 3. Sin batalla en curso y con los dos jugadores: empieza la siguiente. El atacante se alterna.
        if (ps.size() < 2 || !battles.findByGameIdAndStatus(game.getId(), BattleStatus.ACTIVE).isEmpty()) {
            return;
        }
        int played = (int) battles.countByGameId(game.getId());
        if (played >= GameService.BATTLE_TEST_BEST_OF) {
            return;
        }
        GamePlayer attacker = ps.get(played % 2);
        GamePlayer defender = ps.get((played + 1) % 2);
        battleService.createBattle(game, attacker.getUserId(), defender.getUserId(), gameSeconds);
    }

    /**
     * Ganador de la serie al mejor de bestOf con finished batallas jugadas, o null si sigue abierta o acaba en empate:
     * gana quien va delante cuando el otro ya no puede alcanzarlo con las que quedan, o al terminar la última.
     */
    static Long seriesWinner(GamePlayer a, GamePlayer b, int finished, int bestOf) {
        int remaining = Math.max(0, bestOf - finished);
        int lead = a.getBattleWins() - b.getBattleWins();
        if (lead == 0 || Math.abs(lead) <= remaining && remaining > 0) {
            return null;
        }
        return lead > 0 ? a.getUserId() : b.getUserId();
    }

    private static Long userOf(List<BattleSide> sides, int index) {
        return index < sides.size() ? sides.get(index).getUserId() : null;
    }
}
