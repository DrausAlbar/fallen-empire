package com.microgames.fallenempire.game.engine;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GameEventRepository extends JpaRepository<GameEvent, Long> {

    /** Los vencidos (el orden lo pone quien los ejecuta: instante y id). */
    List<GameEvent> findByGameIdAndAtGameSecondsLessThanEqual(Long gameId, long atGameSeconds);

    List<GameEvent> findByGameIdOrderById(Long gameId);
}