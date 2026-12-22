package com.microgames.fallenempire.colony;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ColonyBuildingRepository extends JpaRepository<ColonyBuilding, Long> {

    List<ColonyBuilding> findByColonyIdOrderById(Long colonyId);

    Optional<ColonyBuilding> findByColonyIdAndPositionAndSlot(Long colonyId, int position, int slot);

    boolean existsByTypeCode(String typeCode);
}