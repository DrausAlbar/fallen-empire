package com.microgames.fallenempire.map;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HyperlaneRepository extends JpaRepository<Hyperlane, Long> {

    List<Hyperlane> findByGalaxyIdOrderById(Long galaxyId);
}
