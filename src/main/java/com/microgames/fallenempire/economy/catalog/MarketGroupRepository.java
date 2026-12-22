package com.microgames.fallenempire.economy.catalog;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MarketGroupRepository extends JpaRepository<MarketGroup, Long> {

    Optional<MarketGroup> findByCode(String code);
}
