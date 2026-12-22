package com.microgames.fallenempire.factions.catalog;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FactionRepository extends JpaRepository<Faction, Long> {

    List<Faction> findAllByOrderByCode();

    Optional<Faction> findByCode(String code);
}