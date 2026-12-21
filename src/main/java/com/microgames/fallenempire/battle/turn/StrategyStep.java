package com.microgames.fallenempire.battle.turn;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.rules.BattleRules;
import com.microgames.fallenempire.battle.services.BattleStrategyService;

/** Estrategias: al empezar cada ciclo se aplica la elegida (o se mantiene la actual). La estrategia se elige por fase. */
@Component
public class StrategyStep implements TurnStep {

    private final BattleStrategyService strategies;

    public StrategyStep(BattleStrategyService strategies) {
        this.strategies = strategies;
    }

    @Override
    public void run(TurnContext ctx) {
        if (ctx.battle.getStrategyEveryTurns() != BattleRules.TICKS_PER_PHASE) {
            ctx.battle.setStrategyEveryTurns(BattleRules.TICKS_PER_PHASE);
        }
        if (BattleRules.STRATEGIES_ENABLED) {
            strategies.startCycles(ctx.battleSides, ctx.turn, ctx.battle.getStrategyEveryTurns());
        }
    }
}
