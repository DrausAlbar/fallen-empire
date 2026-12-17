package com.microgames.fallenempire.battle.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.microgames.fallenempire.battle.entities.ShipClassEquipment;

public interface ShipClassEquipmentRepository extends JpaRepository<ShipClassEquipment, Long> {

    List<ShipClassEquipment> findByShipClassId(Long shipClassId);
}
