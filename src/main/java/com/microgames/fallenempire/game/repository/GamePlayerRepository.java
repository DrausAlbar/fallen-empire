package com.microgames.fallenempire.game.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.microgames.fallenempire.game.entities.GamePlayer;

public interface GamePlayerRepository extends JpaRepository<GamePlayer, Long> {

    List<GamePlayer> findByGameIdOrderById(Long gameId);

    boolean existsByGameIdAndUserId(Long gameId, Long userId);

    Optional<GamePlayer> findByGameIdAndUserId(Long gameId, Long userId);

    long countByGameId(Long gameId);

    @Query("select gp.game.id, count(gp) from GamePlayer gp "
         + "where gp.game.id in :ids group by gp.game.id")
    List<Object[]> countPlayersByGameIds(@Param("ids") Collection<Long> ids);

    @Query("select gp.game.id from GamePlayer gp where gp.userId = :userId")
    List<Long> findGameIdsByUserId(@Param("userId") Long userId);
}
