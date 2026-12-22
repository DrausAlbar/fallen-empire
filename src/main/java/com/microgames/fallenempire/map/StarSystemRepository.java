package com.microgames.fallenempire.map;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StarSystemRepository extends JpaRepository<StarSystem, Long> {

    List<StarSystem> findByGalaxyIdOrderById(Long galaxyId);
}
