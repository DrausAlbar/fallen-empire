package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.BattleVisibility;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BattleVisibilityRepository extends JpaRepository<BattleVisibility, Long> {

    List<BattleVisibility> findByObserverSideId(Long sideId);
}
