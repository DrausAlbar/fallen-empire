package com.microgames.fallenempire.game.engine;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EmpireLogRepository extends JpaRepository<EmpireLogEntry, Long> {

    List<EmpireLogEntry> findByPlayerIdOrderByIdDesc(Long playerId);

    long countByPlayerIdAndSeen(Long playerId, boolean seen);
}