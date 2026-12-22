package com.microgames.fallenempire.strategic;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StrategicClockRepository extends JpaRepository<StrategicClock, Long> {

    Optional<StrategicClock> findByGameId(Long gameId);
}