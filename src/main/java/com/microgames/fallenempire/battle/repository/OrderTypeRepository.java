package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.OrderType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderTypeRepository extends JpaRepository<OrderType, Long> {

    Optional<OrderType> findByCode(String code);
    boolean existsByCode(String code);

    /** Con sus clases permitidas cargadas, para cambiarlas fuera de una transacción. */
    @EntityGraph(attributePaths = "allowedClasses")
    Optional<OrderType> findWithClassesByCode(String code);
    List<OrderType> findByInRandomPoolTrue();
}
