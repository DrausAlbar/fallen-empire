package com.microgames.fallenempire.game.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GameStatus;

import jakarta.persistence.LockModeType;

public interface GameRepository extends JpaRepository<Game, Long> {

    /** Bloquea la fila hasta el fin de la transacción (evita pasar del cupo). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from Game g where g.id = :id")
    Optional<Game> findByIdForUpdate(@Param("id") Long id);

    List<Game> findByStatusInOrderByCreatedAtDesc(Collection<GameStatus> statuses);

    List<Game> findByStatusAndStartsAtLessThanEqual(GameStatus status, Instant instant);
    boolean existsByGameTypeCode(String code);

    @Query("select g.id from Game g where g.status = :status")
List<Long> findIdsByStatus(@Param("status") GameStatus status);
}
