package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.StrategyTypeModifier;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StrategyTypeModifierRepository extends JpaRepository<StrategyTypeModifier, Long> {

    List<StrategyTypeModifier> findByStrategyTypeId(Long strategyTypeId);
}
