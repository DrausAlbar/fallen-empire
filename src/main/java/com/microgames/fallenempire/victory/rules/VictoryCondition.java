package com.microgames.fallenempire.victory.rules;

import com.microgames.fallenempire.game.entities.VictoryType;
import com.microgames.fallenempire.game.rules.ColonyModule;

/**
 * Condición de victoria del modo colonias (docs/plan-colonias.md 5.3). La partida la elige por su
 * {@link VictoryType}; el pulso la consulta con la clasificación del momento (paso 9.3).
 */
public interface VictoryCondition extends ColonyModule {

    /** El tipo de victoria de la partida que la usa. */
    VictoryType type();

    @Override
    default String code() {
        return type().name();
    }

    /** Si alguien ha ganado ya, y por qué. Puro: sin base de datos ni azar. */
    VictoryResult evaluate(VictoryStandings standings);
}