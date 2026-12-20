package com.microgames.fallenempire.battle.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.microgames.fallenempire.battle.entities.BattleGhost;

public interface BattleGhostRepository extends JpaRepository<BattleGhost, Long> {

    List<BattleGhost> findByObserverSideId(Long sideId);

    List<BattleGhost> findByObserverSideBattleId(Long battleId);
}
