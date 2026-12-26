package com.microgames.fallenempire.map.catalog;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DistrictZoneRepository extends JpaRepository<DistrictZone, Long> {

    Optional<DistrictZone> findByCode(String code);
}
