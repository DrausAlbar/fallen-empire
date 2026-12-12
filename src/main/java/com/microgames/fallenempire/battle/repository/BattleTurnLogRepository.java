package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.BattleTurnLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BattleTurnLogRepository extends JpaRepository<BattleTurnLog, Long> {

    List<BattleTurnLog> findByBattleIdOrderByTurnNumber(Long battleId);
}
