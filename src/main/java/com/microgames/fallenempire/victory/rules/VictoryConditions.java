package com.microgames.fallenempire.victory.rules;

import java.util.List;
import java.util.Optional;

import com.microgames.fallenempire.game.entities.VictoryType;
import com.microgames.fallenempire.game.rules.ModuleRegistry;

/**
 * Registro de condiciones de victoria del modo colonias. Conquista y economía/prestigio llegan en el paso 14: su
 * clase y una línea aquí. {@code BATTLE_WINS} es de las partidas de batalla y no tiene condición de colonias.
 */
public final class VictoryConditions {

    public static final ModuleRegistry<VictoryCondition> REGISTRY = new ModuleRegistry<>(List.of(
            new SectorPointsVictory()));

    private VictoryConditions() {
    }

    /** La condición del tipo de victoria de una partida, si el modo colonias la tiene. */
    public static Optional<VictoryCondition> forType(VictoryType type) {
        return type == null ? Optional.empty() : REGISTRY.find(type.name());
    }
}