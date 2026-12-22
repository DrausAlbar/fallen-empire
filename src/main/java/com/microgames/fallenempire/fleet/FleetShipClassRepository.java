package com.microgames.fallenempire.fleet;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.microgames.fallenempire.battle.entities.ShipClass;

/**
 * Lectura de las clases de nave del catálogo de batalla para el modo colonias (velocidad, nombre), que no usa los
 * repositorios de la batalla táctica (ArchitectureTest).
 */
public interface FleetShipClassRepository extends JpaRepository<ShipClass, Long> {

    Optional<ShipClass> findByCode(String code);

    List<ShipClass> findAllByOrderById();
}