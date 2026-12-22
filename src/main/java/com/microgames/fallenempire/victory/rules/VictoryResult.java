package com.microgames.fallenempire.victory.rules;

import java.util.List;

/**
 * Lo que decide una condición de victoria: los ganadores (vacío = la partida sigue; varios = victoria compartida,
 * por empate) y el motivo, para el informe.
 */
public record VictoryResult(List<Long> winners, String reason) {

    public VictoryResult {
        winners = List.copyOf(winners);
    }

    /** La partida sigue. */
    public static VictoryResult none() {
        return new VictoryResult(List.of(), null);
    }

    public boolean decided() {
        return !winners.isEmpty();
    }
}