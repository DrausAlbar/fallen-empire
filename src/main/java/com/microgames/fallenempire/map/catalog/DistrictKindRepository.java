package com.microgames.fallenempire.map.catalog;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DistrictKindRepository extends JpaRepository<DistrictKind, Long> {

    Optional<DistrictKind> findByCode(String code);
}
