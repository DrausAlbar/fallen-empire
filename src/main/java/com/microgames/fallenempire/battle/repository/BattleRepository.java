package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BattleRepository extends JpaRepository<Battle, Long> {

    List<Battle> findByStatus(BattleStatus status);

    List<Battle> findByGameIdAndStatus(Long gameId, BattleStatus status);

    long countByGameId(Long gameId);

    /** La última batalla de la partida (la que ve un espectador). */
    Optional<Battle> findFirstByGameIdOrderByIdDesc(Long gameId);

    List<Battle> findByGameIdOrderByIdAsc(Long gameId);
}
