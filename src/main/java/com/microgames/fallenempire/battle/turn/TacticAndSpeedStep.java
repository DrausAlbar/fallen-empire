package com.microgames.fallenempire.battle.turn;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.combat.StatResolver;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ModifierStat;
import com.microgames.fallenempire.battle.repository.BattleActiveModifierRepository;
import com.microgames.fallenempire.battle.repository.BattleStackRepository;
import com.microgames.fallenempire.battle.services.BattleTacticService;

/**
 * Tácticas y velocidad: se activan las tácticas que ya tocan (y la de por defecto en los grupos sin ninguna) y cada
 * grupo toma su velocidad con sus modificadores, que usan los viajes de las órdenes.
 */
@Component
public class TacticAndSpeedStep implements TurnStep {

    private final BattleStackRepository stacks;
    private final BattleActiveModifierRepository modifiers;
    private final BattleTacticService tactics;

    public TacticAndSpeedStep(BattleStackRepository stacks, BattleActiveModifierRepository modifiers,
                              BattleTacticService tactics) {
        this.stacks = stacks;
        this.modifiers = modifiers;
        this.tactics = tactics;
    }

    @Override
    public void run(TurnContext ctx) {
        ctx.beforeOrders = stacks.findBySideBattleId(ctx.battleId);
        tactics.activateDue(ctx.beforeOrders, ctx.turn);
        ctx.speedStats = new StatResolver(
                tactics.withTactics(modifiers.findBySideBattleId(ctx.battleId), ctx.beforeOrders), ctx.turn);
        for (BattleStack s : ctx.beforeOrders) {
            s.setSpeedFactor(ctx.speedStats.apply(ModifierStat.SPEED, s, 1.0));
        }
    }
}
