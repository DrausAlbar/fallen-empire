package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.ShipClassWeapon;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShipClassWeaponRepository extends JpaRepository<ShipClassWeapon, Long> {

    List<ShipClassWeapon> findByShipClassId(Long shipClassId);
}
