package com.microgames.fallenempire.game.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.microgames.fallenempire.game.entities.GameType;

public interface GameTypeRepository extends JpaRepository<GameType, Long> {

    boolean existsByCode(String code);

    List<GameType> findByPremiumFalse();
}
