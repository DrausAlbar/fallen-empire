package com.microgames.fallenempire.battle.combat;

import java.util.List;

import com.microgames.fallenempire.battle.entities.BattleActiveModifier;
import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.ModifierOperation;
import com.microgames.fallenempire.battle.entities.ModifierStat;

/**
 * Aplica los modificadores activos a una estadística de un grupo.
 * Valor final = (base + suma de ADD) * producto de MULTIPLY.
 * Un modificador cuenta si es del mismo bando, no ha caducado y su clase y su grupo (si los tiene) coinciden.
 */
public final class StatResolver {

    private final List<BattleActiveModifier> modifiers;
    private final int turn;

    public StatResolver(List<BattleActiveModifier> modifiers, int turn) {
        this.modifiers = modifiers;
        this.turn = turn;
    }

    public double apply(ModifierStat stat, BattleStack stack, double base) {
        double add = 0;
        double multiply = 1;
        for (BattleActiveModifier m : modifiers) {
            if (m.getStat() != stat || m.getExpiresAtTurn() < turn || m.getStartsAtTurn() > turn) {
                continue;
            }
            if (!m.getSide().getId().equals(stack.getSide().getId())) {
                continue;
            }
            if (m.getShipClass() != null && !m.getShipClass().getId().equals(stack.getShipClass().getId())) {
                continue;
            }
            if (m.getStack() != null && !m.getStack().getId().equals(stack.getId())) {
                continue;
            }
            if (m.getOperation() == ModifierOperation.MULTIPLY) {
                multiply *= m.getAmount();
            } else {
                add += m.getAmount();
            }
        }
        return (base + add) * multiply;
    }
}
