package com.microgames.fallenempire.battle.turn;

import org.springframework.stereotype.Component;

/** Guarda el combate (filas nuevas, borrado de los destruidos y de lo que cuelga de ellos); quedan los supervivientes. */
@Component
public class PersistStep implements TurnStep {

    private final CombatPersistence combatPersistence;

    public PersistStep(CombatPersistence combatPersistence) {
        this.combatPersistence = combatPersistence;
    }

    @Override
    public void run(TurnContext ctx) {
        ctx.deadIds = combatPersistence.persist(ctx.state);
        ctx.survivors = ctx.liveStacks.stream().filter(s -> !ctx.deadIds.contains(s.getId())).toList();
    }
}
