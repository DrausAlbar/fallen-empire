package com.microgames.fallenempire.fleet.catalog;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ShipCostRepository extends JpaRepository<ShipCost, Long> {

    Optional<ShipCost> findByClassCode(String classCode);
}