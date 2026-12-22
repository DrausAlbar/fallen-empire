package com.microgames.fallenempire.warfare.rules;

import java.util.List;

import com.microgames.fallenempire.game.rules.ModuleRegistry;

/** Registro de formas de resolver los combates del mapa. */
public final class BattleResolvers {

    public static final String AUTOMATIC = "AUTOMATIC";
    public static final String TACTICAL = "TACTICAL";

    public static final ModuleRegistry<BattleResolver> REGISTRY = new ModuleRegistry<>(List.of(
            new PlannedBattleResolver(AUTOMATIC, "Combate automático por rondas",
                    "Una ronda cada cierto tiempo de juego, con las estadísticas del catálogo y la postura de cada "
                            + "flota, hasta que un bando se retire o caiga; entre rondas se puede reforzar o retirar.",
                    "7.2"),
            new PlannedBattleResolver(TACTICAL, "Batalla táctica",
                    "El encuentro abre una batalla como las actuales (zonas, órdenes, tic de 5 s). Para un tipo de "
                            + "partida especial.",
                    "17")));

    private BattleResolvers() {
    }
}