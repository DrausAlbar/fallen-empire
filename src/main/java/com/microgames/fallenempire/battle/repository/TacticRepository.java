package com.microgames.fallenempire.battle.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.microgames.fallenempire.battle.entities.Tactic;

public interface TacticRepository extends JpaRepository<Tactic, Long> {

    Optional<Tactic> findByCode(String code);

    List<Tactic> findByShipClassIdOrderByIdAsc(Long shipClassId);
}
