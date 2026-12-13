package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.BattleVisibility;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BattleVisibilityRepository extends JpaRepository<BattleVisibility, Long> {

    List<BattleVisibility> findByObserverSideId(Long sideId);

    /** Lo que cada bando ve de un grupo: se copia al dividirlo. */
    List<BattleVisibility> findByTargetStackId(Long targetStackId);

    /** Todas las filas de una batalla. */
    List<BattleVisibility> findByObserverSideBattleId(Long battleId);
}
