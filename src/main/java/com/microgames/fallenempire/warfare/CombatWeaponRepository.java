package com.microgames.fallenempire.warfare;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.microgames.fallenempire.battle.entities.Weapon;

/** Lectura de las armas del catálogo de batalla para las defensas del modo colonias (sin repositorios tácticos). */
public interface CombatWeaponRepository extends JpaRepository<Weapon, Long> {

    Optional<Weapon> findByCode(String code);
}
