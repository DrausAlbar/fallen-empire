package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.BattleCooldown;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BattleCooldownRepository extends JpaRepository<BattleCooldown, Long> {

    List<BattleCooldown> findBySideId(Long sideId);
}
