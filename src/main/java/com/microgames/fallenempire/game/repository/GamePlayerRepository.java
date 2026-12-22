package com.microgames.fallenempire.game.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.microgames.fallenempire.game.entities.GamePlayer;

public interface GamePlayerRepository extends JpaRepository<GamePlayer, Long> {

    List<GamePlayer> findByGameIdOrderById(Long gameId);

    boolean existsByGameIdAndUserId(Long gameId, Long userId);

    Optional<GamePlayer> findByGameIdAndUserId(Long gameId, Long userId);

    /** Apunta la última visita a la partida si la anterior es de antes de {@code before} (paso 9.4). */
    @Modifying
    @Query("update GamePlayer gp set gp.lastSeenAt = :now where gp.game.id = :gameId and gp.userId = :userId "
            + "and (gp.lastSeenAt is null or gp.lastSeenAt < :before)")
    int markSeen(@Param("gameId") Long gameId, @Param("userId") Long userId, @Param("now") Instant now,
                 @Param("before") Instant before);

    long countByGameId(Long gameId);

    @Query("select gp.game.id, count(gp) from GamePlayer gp "
         + "where gp.game.id in :ids group by gp.game.id")
    List<Object[]> countPlayersByGameIds(@Param("ids") Collection<Long> ids);

    @Query("select gp.game.id from GamePlayer gp where gp.userId = :userId")
    List<Long> findGameIdsByUserId(@Param("userId") Long userId);
}
