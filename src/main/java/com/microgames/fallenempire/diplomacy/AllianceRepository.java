package com.microgames.fallenempire.diplomacy;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AllianceRepository extends JpaRepository<Alliance, Long> {

    List<Alliance> findByGameIdOrderById(Long gameId);
}