package com.microgames.fallenempire.logistics;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LogisticsOrderRepository extends JpaRepository<LogisticsOrder, Long> {

    List<LogisticsOrder> findByGameIdOrderById(Long gameId);

    List<LogisticsOrder> findByOwnerIdOrderById(Long ownerId);

    Optional<LogisticsOrder> findByFleetId(Long fleetId);
}