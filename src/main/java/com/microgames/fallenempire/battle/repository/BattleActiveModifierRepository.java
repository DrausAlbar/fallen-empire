package com.microgames.fallenempire.battle.repository;

import com.microgames.fallenempire.battle.entities.BattleActiveModifier;
import com.microgames.fallenempire.battle.entities.ModifierSource;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BattleActiveModifierRepository extends JpaRepository<BattleActiveModifier, Long> {

    List<BattleActiveModifier> findBySideId(Long sideId);

    List<BattleActiveModifier> findBySideBattleId(Long battleId);

    /** Al cancelar una misión se retiran los modificadores de su orden. */
    void deleteByStackIdAndModifierSource(Long stackId, ModifierSource modifierSource);

    /** Al empezar un ciclo de estrategia se retiran los modificadores de la anterior. */
    void deleteBySideIdAndModifierSource(Long sideId, ModifierSource modifierSource);

    /** Al cancelar una orden de todo el bando (órdenes de la capital) se retiran sus modificadores. */
    void deleteBySideIdAndModifierSourceAndSourceCodeAndStackIsNull(Long sideId, ModifierSource modifierSource,
                                                                    String sourceCode);

    /** Limpieza de modificadores caducados (expiresAtTurn es el último turno en que valen). */
    void deleteBySideBattleIdAndExpiresAtTurnLessThan(Long battleId, int turn);
}
