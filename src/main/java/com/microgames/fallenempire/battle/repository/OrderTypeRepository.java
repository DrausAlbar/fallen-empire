package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.OrderType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderTypeRepository extends JpaRepository<OrderType, Long> {

    Optional<OrderType> findByCode(String code);
    boolean existsByCode(String code);
    List<OrderType> findByInRandomPoolTrue();
}
