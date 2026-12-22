package com.microgames.fallenempire.warfare;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.microgames.fallenempire.battle.entities.ShipClassWeapon;

/**
 * Lectura de las armas de cada clase del catálogo de batalla para el combate automático, que no usa los repositorios
 * de la batalla táctica (ArchitectureTest).
 */
public interface CombatLoadoutRepository extends JpaRepository<ShipClassWeapon, Long> {

    List<ShipClassWeapon> findAllByOrderById();
}
