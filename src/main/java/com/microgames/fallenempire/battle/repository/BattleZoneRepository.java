package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.BattleZone;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BattleZoneRepository extends JpaRepository<BattleZone, Long> {

    List<BattleZone> findAllByOrderByAxisIndex();
    boolean existsByCode(String code);
}
