package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.BattleActiveModifier;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BattleActiveModifierRepository extends JpaRepository<BattleActiveModifier, Long> {

    List<BattleActiveModifier> findBySideId(Long sideId);
}
