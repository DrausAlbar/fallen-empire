package com.microgames.fallenempire.map;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanetRepository extends JpaRepository<Planet, Long> {

    List<Planet> findByGalaxyIdOrderById(Long galaxyId);

    List<Planet> findBySystemIdOrderById(Long systemId);

    List<Planet> findBySystemSectorIdOrderById(Long sectorId);
}
