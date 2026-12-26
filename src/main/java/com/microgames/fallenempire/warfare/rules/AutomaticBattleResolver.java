package com.microgames.fallenempire.warfare.rules;

import java.util.List;
import java.util.Random;

/** Combate automático por rondas (docs/plan-colonias.md 7.2): una ronda por pulso con {@link AutoCombat}. */
public final class AutomaticBattleResolver implements BattleResolver {

    @Override
    public String code() {
        return BattleResolvers.AUTOMATIC;
    }

    @Override
    public String name() {
        return "Combate automático por rondas";
    }

    @Override
    public String description() {
        return "Una ronda en cada turno de trabajo con las estadísticas del catálogo y la postura de cada flota, "
                + "hasta que un "
                + "bando se retire o caiga; entre rondas se puede reforzar o retirar.";
    }

    @Override
    public void resolveRound(List<CombatStack> stacks, Random rng, Hostility hostility) {
        AutoCombat.round(stacks, rng, hostility);
    }
}
