package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.BattleSide;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BattleSideRepository extends JpaRepository<BattleSide, Long> {

    List<BattleSide> findByBattleId(Long battleId);
}
