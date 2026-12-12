package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.StrategyType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StrategyTypeRepository extends JpaRepository<StrategyType, Long> {

    Optional<StrategyType> findByCode(String code);
    boolean existsByCode(String code);
}
