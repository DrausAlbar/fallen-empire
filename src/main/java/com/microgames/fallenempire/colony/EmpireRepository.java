package com.microgames.fallenempire.colony;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EmpireRepository extends JpaRepository<Empire, Long> {

    List<Empire> findByGameIdOrderById(Long gameId);

    Optional<Empire> findByPlayerId(Long playerId);

    long countByGameId(Long gameId);
}