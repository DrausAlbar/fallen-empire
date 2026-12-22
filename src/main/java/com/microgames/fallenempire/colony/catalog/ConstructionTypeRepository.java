package com.microgames.fallenempire.colony.catalog;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ConstructionTypeRepository extends JpaRepository<ConstructionType, Long> {

    Optional<ConstructionType> findByCode(String code);

    List<ConstructionType> findAllByOrderByCode();
}