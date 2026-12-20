package com.microgames.fallenempire.battle.services;

import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleActiveModifier;
import com.microgames.fallenempire.battle.entities.BattleSide;
import com.microgames.fallenempire.battle.entities.BattleStatus;
import com.microgames.fallenempire.battle.entities.ModifierSource;
import com.microgames.fallenempire.battle.entities.StrategyType;
import com.microgames.fallenempire.battle.entities.StrategyTypeModifier;
import com.microgames.fallenempire.battle.repository.BattleActiveModifierRepository;
import com.microgames.fallenempire.battle.repository.BattleSideRepository;
import com.microgames.fallenempire.battle.repository.StrategyTypeModifierRepository;
import com.microgames.fallenempire.battle.repository.StrategyTypeRepository;
import com.microgames.fallenempire.game.repository.GameRepository;

/**
 * Estrategias de cada bando: bufos para todos sus grupos que duran un ciclo de strategyEveryTurns turnos (4).
 * El jugador elige en cualquier momento la del próximo ciclo (BattleSide.pendingStrategy); al empezar el ciclo se
 * aplica la elegida, o sigue la actual, y la primera vez la estrategia por defecto (Patrullas de combate).
 */
@Service
public class BattleStrategyService {

    private final GameRepository games;
    private final BattleSideRepository sides;
    private final StrategyTypeRepository strategyTypes;
    private final StrategyTypeModifierRepository strategyModifiers;
    private final BattleActiveModifierRepository activeModifiers;

    public BattleStrategyService(GameRepository games, BattleSideRepository sides,
                                 StrategyTypeRepository strategyTypes,
                                 StrategyTypeModifierRepository strategyModifiers,
                                 BattleActiveModifierRepository activeModifiers) {
        this.games = games;
        this.sides = sides;
        this.strategyTypes = strategyTypes;
        this.strategyModifiers = strategyModifiers;
        this.activeModifiers = activeModifiers;
    }

    /** Estrategias que se pueden elegir, por id (la de por defecto primero). */
    public List<StrategyType> available() {
        // En rediseño: solo la de por defecto
        return strategyTypes.findAll().stream().filter(StrategyType::isDefaultStrategy)
                .sorted(Comparator.comparing((StrategyType t) -> !t.isDefaultStrategy())
                        .thenComparing(StrategyType::getId))
                .toList();
    }

    /**
     * Al resolver un turno: los bandos cuyo ciclo ha terminado empiezan uno nuevo con la estrategia elegida, la actual
     * o la de por defecto. Si no pueden pagarla, la de por defecto. Sus modificadores valen para todos los grupos del
     * bando hasta el último turno del ciclo.
     */
    @Transactional
    public void startCycles(List<BattleSide> battleSides, int turn, int everyTurns) {
        int cycle = Math.max(1, everyTurns);
        StrategyType fallback = null;
        for (BattleSide side : battleSides) {
            if (turn <= side.getStrategyEndsAtTurn()) {
                continue;
            }
            if (fallback == null) {
                fallback = available().stream().filter(StrategyType::isDefaultStrategy).findFirst().orElse(null);
            }
            StrategyType next = side.getPendingStrategy() != null ? side.getPendingStrategy()
                    : side.getCurrentStrategy() != null ? side.getCurrentStrategy() : fallback;
            if (next != null && next.getCommandCost() > side.getCommandPoints()) {
                next = fallback;
            }
            int lastTurn = turn + cycle - 1;
            activeModifiers.deleteBySideIdAndModifierSource(side.getId(), ModifierSource.STRATEGY);
            if (next != null) {
                side.setCommandPoints(side.getCommandPoints() - next.getCommandCost());
                // En rediseño: las estrategias no tienen efectos (no se copian sus modificadores)
                for (StrategyTypeModifier m : List.<StrategyTypeModifier>of()) {
                    BattleActiveModifier copy = new BattleActiveModifier();
                    copy.setSide(side);
                    copy.setStack(null);   // todos los grupos del bando
                    copy.setModifierSource(ModifierSource.STRATEGY);
                    copy.setSourceCode(next.getCode());
                    copy.setShipClass(m.getShipClass());
                    copy.setStat(m.getStat());
                    copy.setOperation(m.getOperation());
                    copy.setAmount(m.getAmount());
                    copy.setExpiresAtTurn(lastTurn);
                    activeModifiers.save(copy);
                }
            }
            side.setCurrentStrategy(next);
            side.setPendingStrategy(null);
            side.setStrategyEndsAtTurn(lastTurn);
            sides.save(side);
        }
    }

    /** El jugador elige la estrategia del próximo ciclo. Vacío = guardada; si no, los errores. */
    @Transactional
    public List<String> choose(Long gameId, Long userId, Long strategyId) {
        if (!com.microgames.fallenempire.battle.rules.BattleRules.STRATEGIES_ENABLED) {
            return List.of("Las estrategias están desactivadas mientras se rediseñan.");
        }
        // Se bloquea la partida igual que hace el tic: la elección no se cuela mientras se resuelve el turno.
        if (games.findByIdForUpdate(gameId).isEmpty()) {
            return List.of("La partida no existe.");
        }
        BattleSide side = sides.findFirstByBattleGameIdAndUserIdOrderByBattleIdDesc(gameId, userId).orElse(null);
        if (side == null) {
            return List.of("No tienes ninguna batalla en esta partida.");
        }
        Battle battle = side.getBattle();
        if (battle.getStatus() != BattleStatus.ACTIVE) {
            return List.of("La batalla ya ha terminado.");
        }
        StrategyType chosen = strategyId == null ? null : strategyTypes.findById(strategyId).orElse(null);
        if (chosen == null) {
            return List.of("Esa estrategia no existe.");
        }
        boolean same = side.getCurrentStrategy() != null && side.getCurrentStrategy().getId().equals(chosen.getId());
        side.setPendingStrategy(same ? null : chosen);
        sides.save(side);
        return List.of();
    }
}
