package com.microgames.fallenempire.map;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GalaxyRepository extends JpaRepository<Galaxy, Long> {

    Optional<Galaxy> findByGameId(Long gameId);
}
