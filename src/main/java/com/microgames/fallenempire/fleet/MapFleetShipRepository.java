package com.microgames.fallenempire.fleet;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MapFleetShipRepository extends JpaRepository<MapFleetShip, Long> {

    List<MapFleetShip> findByFleetIdOrderByClassCode(Long fleetId);

    Optional<MapFleetShip> findByFleetIdAndClassCode(Long fleetId, String classCode);
}