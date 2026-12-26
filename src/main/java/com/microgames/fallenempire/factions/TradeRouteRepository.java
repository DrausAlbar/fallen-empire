package com.microgames.fallenempire.factions;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TradeRouteRepository extends JpaRepository<TradeRoute, Long> {

    List<TradeRoute> findByOwnerIdOrderById(Long ownerId);

    long countByOwnerId(Long ownerId);
}
