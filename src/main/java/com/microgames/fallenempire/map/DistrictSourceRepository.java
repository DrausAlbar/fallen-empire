package com.microgames.fallenempire.map;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DistrictSourceRepository extends JpaRepository<DistrictSource, Long> {

    List<DistrictSource> findByDistrictPlanetGalaxyIdOrderById(Long galaxyId);
    List<DistrictSource> findByDistrictIdOrderBySlotAscIdAsc(Long districtId);
}
