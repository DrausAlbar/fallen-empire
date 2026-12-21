package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.BattleTurnLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BattleTurnLogRepository extends JpaRepository<BattleTurnLog, Long> {

    List<BattleTurnLog> findByBattleIdOrderByTurnNumber(Long battleId);

    /** Los informes de las últimas rondas, la más reciente primero (los que se pueden revisar en la batalla). */
    List<BattleTurnLog> findTop10ByBattleIdOrderByTurnNumberDesc(Long battleId);

    /** El informe de una ronda (turnNumber = número de ronda). */
    java.util.Optional<BattleTurnLog> findByBattleIdAndTurnNumber(Long battleId, int turnNumber);
}
