package com.microgames.fallenempire.colony;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ColonyConstructionRepository extends JpaRepository<ColonyConstruction, Long> {

    /** La cola de una colonia, en orden (la primera, en marcha). */
    List<ColonyConstruction> findByColonyIdOrderById(Long colonyId);

    boolean existsByTypeCode(String typeCode);
}