package com.microgames.fallenempire.battle.combat;

import java.util.random.RandomGenerator;

/**
 * Lo que comparten las fases del combate en un tick: el estado, el catálogo, los modificadores activos, las filas de
 * visibilidad y adquisición y el único generador de azar del turno (el mismo que usaron las órdenes; no crear otros).
 */
public record CombatContext(CombatState st, CombatCatalog cat, StatResolver stats, CombatLinks links,
                            RandomGenerator rng) {

    /** Contexto del tick: los modificadores del turno y los índices de filas, sin tocar todavía el estado. */
    public static CombatContext of(CombatState st, CombatCatalog cat, RandomGenerator rng) {
        return new CombatContext(st, cat, new StatResolver(st.modifiers(), st.turn()), new CombatLinks(st), rng);
    }
}
