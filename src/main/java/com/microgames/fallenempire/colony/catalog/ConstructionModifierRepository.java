package com.microgames.fallenempire.colony.catalog;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ConstructionModifierRepository extends JpaRepository<ConstructionModifier, Long> {

    List<ConstructionModifier> findByConstructionCode(String constructionCode);
}
