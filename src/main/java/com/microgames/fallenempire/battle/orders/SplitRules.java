package com.microgames.fallenempire.battle.orders;

import java.util.Optional;

import com.microgames.fallenempire.battle.entities.BattleStack;
import com.microgames.fallenempire.battle.entities.StackStatus;
import com.microgames.fallenempire.battle.maneuvers.StackManeuvers;
import com.microgames.fallenempire.battle.rules.BattleRules;

/**
 * Dividir un grupo: separar un número de naves en un grupo nuevo, en la misma zona, para darle sus propias órdenes
 * (las órdenes van siempre con el grupo entero: BattleRules.WHOLE_GROUP_PERCENT). Puro, sin BD.
 *
 * Se puede si el grupo está en posición y sin orden en ejecución (artillería esperando o efecto en curso), si se
 * separa de 1 nave a todas menos una y si el bando no ha llegado al tope de grupos (BattleRules.MAX_GROUPS_PER_SIDE).
 */
public final class SplitRules {

    /** Lo menos que se puede separar. */
    public static final int MIN_SHIPS = 1;

    public static final String BUSY = "Ocupado: solo se puede dividir un grupo en posición y sin orden en curso.";
    public static final String TOO_SMALL = "Con una sola nave no se puede dividir.";
    public static final String COUNT_INVALID = "Elige de 1 nave a todas menos una.";
    public static final String GROUP_LIMIT = "El bando ya tiene " + BattleRules.MAX_GROUPS_PER_SIDE + " grupos.";

    private SplitRules() {
    }

    /** Lo más que se puede separar: todas menos una. */
    public static int maxShips(BattleStack stack) {
        return stack.getShipCount() - 1;
    }

    /** Si el grupo se puede dividir ahora, con cualquier número de naves; si no, por qué. */
    public static Optional<String> canSplit(BattleStack stack, int sideGroupCount, int turn) {
        if (stack.getStatus() != StackStatus.IN_POSITION || StackManeuvers.barragePending(stack, turn)
                || StackManeuvers.effectActive(stack, turn)) {
            return Optional.of(BUSY);
        }
        if (stack.getShipCount() <= MIN_SHIPS) {
            return Optional.of(TOO_SMALL);
        }
        if (sideGroupCount >= BattleRules.MAX_GROUPS_PER_SIDE) {
            return Optional.of(GROUP_LIMIT);
        }
        return Optional.empty();
    }

    /** Si se pueden separar esas naves ahora; si no, por qué. */
    public static Optional<String> validate(BattleStack stack, int ships, int sideGroupCount, int turn) {
        Optional<String> blocked = canSplit(stack, sideGroupCount, turn);
        if (blocked.isPresent()) {
            return blocked;
        }
        return ships < MIN_SHIPS || ships > maxShips(stack) ? Optional.of(COUNT_INVALID) : Optional.empty();
    }
}
