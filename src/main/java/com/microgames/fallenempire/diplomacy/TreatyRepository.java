package com.microgames.fallenempire.diplomacy;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TreatyRepository extends JpaRepository<Treaty, Long> {

    List<Treaty> findByGameIdOrderById(Long gameId);
}