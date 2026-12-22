package com.microgames.fallenempire.map;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SectorRepository extends JpaRepository<Sector, Long> {

    List<Sector> findByGalaxyIdOrderById(Long galaxyId);
}
