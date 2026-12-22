package com.microgames.fallenempire.colony;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ColonyRepository extends JpaRepository<Colony, Long> {

    List<Colony> findByGameIdOrderById(Long gameId);

    List<Colony> findByOwnerIdOrderById(Long ownerId);

    Optional<Colony> findByPlanetId(Long planetId);
}