package com.microgames.fallenempire.fleet;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ShipOrderRepository extends JpaRepository<ShipOrder, Long> {

    /** La cola del astillero de una colonia, en orden (el primero, en marcha). */
    List<ShipOrder> findByColonyIdOrderById(Long colonyId);
}