package com.microgames.fallenempire.battle.turn;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.entities.BattleStatus;
import com.microgames.fallenempire.battle.repository.BattleRepository;

/** Reloj de la batalla: el turno queda resuelto, se programa el siguiente y, si terminó, se anota cómo. */
@Component
public class ClockStep implements TurnStep {

    private final BattleRepository battles;

    public ClockStep(BattleRepository battles) {
        this.battles = battles;
    }

    @Override
    public void run(TurnContext ctx) {
        ctx.battle.setTurnNumber(ctx.turn);
        ctx.battle.setNextTurnAtGameSeconds(ctx.turnGameSeconds + ctx.battle.getTurnDurationSeconds());
        if (ctx.report.finished()) {
            ctx.battle.setStatus(BattleStatus.FINISHED);
            ctx.battle.setEndReason(ctx.report.endReason());
            ctx.battle.setWinnerRole(ctx.report.winner());
        }
        battles.save(ctx.battle);
    }
}
