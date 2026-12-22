package com.microgames.fallenempire.warfare.rules;

import com.microgames.fallenempire.game.rules.ColonyModule;
import com.microgames.fallenempire.game.rules.ProtectionMode;

/**
 * Protección de las colonias en una partida (docs/plan-colonias.md 5.3 y paso 7.6). La partida la elige por su
 * {@link ProtectionMode}; el asedio le pregunta si su objetivo se permite.
 */
public interface ProtectionPolicy extends ColonyModule {

    /** El modo de protección de la partida que la usa. */
    ProtectionMode mode();

    @Override
    default String code() {
        return mode().name();
    }

    @Override
    default String name() {
        return mode().getLabel();
    }

    /** Si una flota puede asediar una colonia con ese objetivo. */
    boolean allows(SiegeObjective objective);

    /** Si da el periodo de paz al empezar y la protección de novato ({@link ShieldRules}). */
    boolean shields();
}