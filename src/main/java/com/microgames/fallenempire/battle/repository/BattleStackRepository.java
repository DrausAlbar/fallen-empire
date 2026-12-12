package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.BattleStack;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BattleStackRepository extends JpaRepository<BattleStack, Long> {

    List<BattleStack> findBySideBattleId(Long battleId);
}
