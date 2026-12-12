package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.OrderTypeModifier;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderTypeModifierRepository extends JpaRepository<OrderTypeModifier, Long> {

    List<OrderTypeModifier> findByOrderTypeId(Long orderTypeId);
}
