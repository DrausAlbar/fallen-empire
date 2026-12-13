package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.BattleCooldown;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BattleCooldownRepository extends JpaRepository<BattleCooldown, Long> {

    List<BattleCooldown> findByStackId(Long stackId);

    /** Para cargar de una vez los CD de todos los grupos de la batalla. */
    List<BattleCooldown> findByStackIdIn(Collection<Long> stackIds);
}
