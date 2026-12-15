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
 * Cada victoria suma un punto (los empates no suman) y gana la partida quien llega antes a
 * GameService.BATTLE_TEST_WINS_TO_WIN. En cuanto termina una batalla empieza la siguiente, alternando el atacante.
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

        // 2. ¿Alguien llegó a las victorias necesarias? La partida termina.
        GamePlayer champion = ps.stream()
                .filter(p -> p.getBattleWins() >= GameService.BATTLE_TEST_WINS_TO_WIN)
                .findFirst().orElse(null);
        if (champion != null) {
            game.setWinnerUserId(champion.getUserId());
            game.finish(now);
            stats.recordGame(champion.getUserId(), ps.stream().map(GamePlayer::getUserId).toList());
            return;
        }

        // 3. Sin batalla en curso y con los dos jugadores: empieza la siguiente. El atacante se alterna.
        if (ps.size() < 2 || !battles.findByGameIdAndStatus(game.getId(), BattleStatus.ACTIVE).isEmpty()) {
            return;
        }
        int played = (int) battles.countByGameId(game.getId());
        GamePlayer attacker = ps.get(played % 2);
        GamePlayer defender = ps.get((played + 1) % 2);
        battleService.createBattle(game, attacker.getUserId(), defender.getUserId(), gameSeconds);
    }

    private static Long userOf(List<BattleSide> sides, int index) {
        return index < sides.size() ? sides.get(index).getUserId() : null;
    }
}
