package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BattleSideRepository extends JpaRepository<BattleSide, Long> {

    List<BattleSide> findByBattleId(Long battleId);

    /** ¿Tiene ese usuario una batalla en ese estado dentro de la partida? */
    boolean existsByBattleGameIdAndBattleStatusAndUserId(Long gameId, BattleStatus status, Long userId);
}
