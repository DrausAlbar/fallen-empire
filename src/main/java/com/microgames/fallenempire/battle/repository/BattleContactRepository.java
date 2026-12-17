package com.microgames.fallenempire.battle.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.microgames.fallenempire.battle.entities.BattleContact;

public interface BattleContactRepository extends JpaRepository<BattleContact, Long> {

    List<BattleContact> findByObserverSideId(Long sideId);

    List<BattleContact> findByObserverSideBattleId(Long battleId);

    List<BattleContact> findByTargetStackId(Long targetStackId);

    List<BattleContact> findByTargetStackIdIn(Collection<Long> targetStackIds);
}
