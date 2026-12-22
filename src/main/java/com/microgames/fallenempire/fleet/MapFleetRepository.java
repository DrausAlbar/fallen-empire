package com.microgames.fallenempire.fleet;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MapFleetRepository extends JpaRepository<MapFleet, Long> {

    List<MapFleet> findByGameIdOrderById(Long gameId);

    List<MapFleet> findByOwnerIdOrderById(Long ownerId);
}