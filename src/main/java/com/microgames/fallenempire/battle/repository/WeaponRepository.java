package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.Weapon;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WeaponRepository extends JpaRepository<Weapon, Long> {

    Optional<Weapon> findByCode(String code);
    boolean existsByCode(String code);
}
