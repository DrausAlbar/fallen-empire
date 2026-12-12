package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.ShipClass;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShipClassRepository extends JpaRepository<ShipClass, Long> {

    Optional<ShipClass> findByCode(String code);
    boolean existsByCode(String code);
}
