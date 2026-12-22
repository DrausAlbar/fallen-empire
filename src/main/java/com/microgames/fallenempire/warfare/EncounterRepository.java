package com.microgames.fallenempire.warfare;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EncounterRepository extends JpaRepository<Encounter, Long> {

    List<Encounter> findByGameIdOrderById(Long gameId);
}