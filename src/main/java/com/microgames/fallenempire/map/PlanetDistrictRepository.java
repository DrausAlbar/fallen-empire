package com.microgames.fallenempire.map;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanetDistrictRepository extends JpaRepository<PlanetDistrict, Long> {

    List<PlanetDistrict> findByPlanetGalaxyIdOrderById(Long galaxyId);

    List<PlanetDistrict> findByPlanetIdOrderByPosition(Long planetId);

    /** Los distritos cuyo código de terreno empieza así (los del modelo anterior). */
    List<PlanetDistrict> findByKindCodeStartingWithOrderById(String prefix);
}
