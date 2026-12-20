package com.microgames.fallenempire.battle.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.microgames.fallenempire.battle.entities.TacticModifier;

public interface TacticModifierRepository extends JpaRepository<TacticModifier, Long> {
}
