package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BattleSideRepository extends JpaRepository<BattleSide, Long> {

    List<BattleSide> findByBattleId(Long battleId);

    /** ¿Tiene ese usuario una batalla en ese estado dentro de la partida? */
    boolean existsByBattleGameIdAndBattleStatusAndUserId(Long gameId, BattleStatus status, Long userId);

    /** Bando más reciente (por batalla) de un usuario en una partida: la batalla que se muestra en pantalla. */
    Optional<BattleSide> findFirstByBattleGameIdAndUserIdOrderByBattleIdDesc(Long gameId, Long userId);
}
