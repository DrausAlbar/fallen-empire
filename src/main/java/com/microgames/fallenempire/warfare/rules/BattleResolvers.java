package com.microgames.fallenempire.warfare.rules;

import java.util.List;

import com.microgames.fallenempire.game.rules.ModuleRegistry;

/** Registro de formas de resolver los combates del mapa. */
public final class BattleResolvers {

    public static final String AUTOMATIC = "AUTOMATIC";
    public static final String TACTICAL = "TACTICAL";

    public static final ModuleRegistry<BattleResolver> REGISTRY = new ModuleRegistry<>(List.of(
            new AutomaticBattleResolver(),
            new PlannedBattleResolver(TACTICAL, "Batalla táctica",
                    "El encuentro abre una batalla como las actuales (zonas, órdenes, tic de 5 s). Para un tipo de "
                            + "partida especial.",
                    "17")));

    private BattleResolvers() {
    }
}