package com.microgames.fallenempire.map;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanetTraitRepository extends JpaRepository<PlanetTrait, Long> {

    List<PlanetTrait> findByPlanetGalaxyIdOrderById(Long galaxyId);
    List<PlanetTrait> findByPlanetIdOrderById(Long planetId);
}
