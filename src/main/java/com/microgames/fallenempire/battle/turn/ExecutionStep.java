package com.microgames.fallenempire.battle.turn;

import java.util.HashMap;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.maneuvers.OrderExecutionService;
import com.microgames.fallenempire.battle.repository.BattleStackRepository;

/**
 * Ejecución de las órdenes: primero los refuerzos, después el resto (dividir, lanzar misiones, retiradas). Las
 * divisiones y refuerzos cambian los grupos: se vuelven a leer, y se apuntan sus naves antes del combate.
 */
@Component
public class ExecutionStep implements TurnStep {

    private final OrderExecutionService execution;
    private final BattleStackRepository stacks;

    public ExecutionStep(OrderExecutionService execution, BattleStackRepository stacks) {
        this.execution = execution;
        this.stacks = stacks;
    }

    @Override
    public void run(TurnContext ctx) {
        ctx.maneuvers.addAll(execution.applyReinforcements(ctx.assignments));
        ctx.maneuvers.addAll(execution.applyOrders(ctx.assignments, ctx.turn, ctx.geometry));
        ctx.liveStacks = stacks.findBySideBattleId(ctx.battleId);
        ctx.shipsBefore = new HashMap<>();
        for (BattleStack s : ctx.liveStacks) {
            ctx.shipsBefore.put(s.getId(), s.getShipCount());
        }
    }
}
