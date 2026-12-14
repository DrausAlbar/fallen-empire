package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.BattleAcquisition;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BattleAcquisitionRepository extends JpaRepository<BattleAcquisition, Long> {

    /** Todas las filas de una batalla. */
    List<BattleAcquisition> findByAttackerStackSideBattleId(Long battleId);

    List<BattleAcquisition> findByAttackerStackId(Long attackerStackId);

    List<BattleAcquisition> findByTargetStackId(Long targetStackId);
}
