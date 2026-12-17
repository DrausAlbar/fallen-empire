package com.microgames.fallenempire.battle.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.microgames.fallenempire.battle.entities.BattleSettings;

public interface BattleSettingsRepository extends JpaRepository<BattleSettings, Long> {

    Optional<BattleSettings> findFirstByOrderByIdAsc();
}
