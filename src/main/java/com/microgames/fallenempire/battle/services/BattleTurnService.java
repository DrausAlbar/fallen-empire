package com.microgames.fallenempire.battle.services;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.battle.entities.Battle;
import com.microgames.fallenempire.battle.entities.BattleStatus;
import com.microgames.fallenempire.battle.repository.BattleRepository;
import com.microgames.fallenempire.battle.repository.BattleSideRepository;
import com.microgames.fallenempire.battle.repository.BattleZoneRepository;
import com.microgames.fallenempire.battle.turn.ClockStep;
import com.microgames.fallenempire.battle.turn.CombatStep;
import com.microgames.fallenempire.battle.turn.ExecutionStep;
import com.microgames.fallenempire.battle.turn.MissionAftermathStep;
import com.microgames.fallenempire.battle.turn.OrderStep;
import com.microgames.fallenempire.battle.turn.PersistStep;
import com.microgames.fallenempire.battle.turn.ReportStep;
import com.microgames.fallenempire.battle.turn.StrategyStep;
import com.microgames.fallenempire.battle.turn.TacticAndSpeedStep;
import com.microgames.fallenempire.battle.turn.TurnContext;
import com.microgames.fallenempire.battle.turn.TurnStep;

/**
 * Resuelve los turnos de batalla que ya tocan. Lo llama GameTickProcessor, que ya tiene la partida bloqueada,
 * así que dos ticks nunca resuelven la misma batalla a la vez.
 *
 * Un turno es una lista fija de etapas (battle/turn, TurnStep) que se pasan un TurnContext:
 *   1. estrategias  2. tácticas y velocidad
 *   3. órdenes efectivas de cada grupo (pedida -> predeterminada -> azar válido -> HOLD)
 *   4. ejecución: refuerzos, divisiones y misiones nuevas
 *   5. combate (CombatEngine) y memoria de contactos
 *   6. guardar cambios y borrar grupos destruidos
 *   7. secuelas de las misiones, combustible, avance de misiones (llegadas, vueltas, enfriamientos) y caducidad de
 *      modificadores
 *   8. reloj de la batalla  9. informe de la ronda
 */
@Service
public class BattleTurnService {

    private static final int MAX_CATCH_UP_TURNS = 50;   // tope por tick si el servidor estuvo parado

    private final BattleRepository battles;
    private final BattleSideRepository sides;
    private final BattleZoneRepository zones;
    private final List<TurnStep> steps;

    public BattleTurnService(BattleRepository battles, BattleSideRepository sides, BattleZoneRepository zones,
                             StrategyStep strategy, TacticAndSpeedStep tacticAndSpeed, OrderStep orders,
                             ExecutionStep execution, CombatStep combat, PersistStep persist,
                             MissionAftermathStep missionAftermath, ClockStep clock, ReportStep report) {
        this.battles = battles;
        this.sides = sides;
        this.zones = zones;
        // El orden importa (azar compartido y lecturas de la BD): no reordenar sin regenerar a propósito las huellas.
        this.steps = List.of(strategy, tacticAndSpeed, orders, execution, combat, persist, missionAftermath, clock,
                report);
    }

    /** Resuelve todos los turnos vencidos de las batallas activas de una partida. */
    @Transactional
    public void resolveDueTurns(Long gameId, long gameSeconds) {
        for (Battle battle : battles.findByGameIdAndStatus(gameId, BattleStatus.ACTIVE)) {
            if (BattleService.waitingStart(sides.findByBattleId(battle.getId()))) {
                continue;   // pantalla previa: aún falta que alguien pulse "Empezar"
            }
            int resolved = 0;
            while (battle.getStatus() == BattleStatus.ACTIVE
                    && gameSeconds >= battle.getNextTurnAtGameSeconds()
                    && resolved < MAX_CATCH_UP_TURNS) {
                resolveTurn(battle);
                resolved++;
            }
        }
    }

    private void resolveTurn(Battle battle) {
        TurnContext ctx = TurnContext.start(battle, sides.findByBattleId(battle.getId()),
                zones.findAllByOrderByAxisIndex());
        for (TurnStep step : steps) {
            step.run(ctx);
        }
    }
}
