package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.BattleOrder;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BattleOrderRepository extends JpaRepository<BattleOrder, Long> {

    List<BattleOrder> findByStackSideBattleIdAndTurnNumber(Long battleId, int turnNumber);
}
