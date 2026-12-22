package com.microgames.fallenempire.economy.catalog;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductionBuildingRepository extends JpaRepository<ProductionBuilding, Long> {

    Optional<ProductionBuilding> findByCode(String code);
}
