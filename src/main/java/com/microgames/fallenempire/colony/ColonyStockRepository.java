package com.microgames.fallenempire.colony;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ColonyStockRepository extends JpaRepository<ColonyStock, Long> {

    List<ColonyStock> findByColonyIdOrderByResourceCode(Long colonyId);

    Optional<ColonyStock> findByColonyIdAndResourceCode(Long colonyId, String resourceCode);
}