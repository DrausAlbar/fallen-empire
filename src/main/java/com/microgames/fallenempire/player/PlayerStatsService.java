package com.microgames.fallenempire.player;

import java.util.Collection;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Suma victorias y derrotas al historial de los jugadores (fe_player_stats). Los userId null son el bot y no cuentan.
 * La fila se crea la primera vez que hace falta.
 */
@Service
public class PlayerStatsService {

    private final PlayerStatsRepository repository;

    public PlayerStatsService(PlayerStatsRepository repository) {
        this.repository = repository;
    }

    /** Batalla con ganador: una victoria para él y una derrota para el otro. */
    @Transactional
    public void recordBattle(Long winnerUserId, Long loserUserId) {
        if (winnerUserId != null) {
            stats(winnerUserId).addBattleWin();
        }
        if (loserUserId != null) {
            stats(loserUserId).addBattleLoss();
        }
    }

    /** Batalla en empate: un empate para cada uno. */
    @Transactional
    public void recordBattleDraw(Long userIdA, Long userIdB) {
        if (userIdA != null) {
            stats(userIdA).addBattleDraw();
        }
        if (userIdB != null) {
            stats(userIdB).addBattleDraw();
        }
    }

    /** Partida terminada: una victoria para el ganador y una derrota para los demás jugadores. */
    @Transactional
    public void recordGame(Long winnerUserId, Collection<Long> playerUserIds) {
        for (Long userId : playerUserIds) {
            if (userId == null) {
                continue;
            }
            if (userId.equals(winnerUserId)) {
                stats(userId).addGameWin();
            } else {
                stats(userId).addGameLoss();
            }
        }
    }

    /** Partida en empate: un empate de partida para cada jugador. */
    @Transactional
    public void recordGameDraw(Collection<Long> playerUserIds) {
        for (Long userId : playerUserIds) {
            if (userId != null) {
                stats(userId).addGameDraw();
            }
        }
    }

    @Transactional(readOnly = true)
    public PlayerRecord record(Long userId) {
        if (userId == null) {
            return PlayerRecord.EMPTY;
        }
        return repository.findById(userId).map(PlayerRecord::of).orElse(PlayerRecord.EMPTY);
    }

    private PlayerStats stats(Long userId) {
        return repository.findById(userId).orElseGet(() -> repository.save(new PlayerStats(userId)));
    }
}
