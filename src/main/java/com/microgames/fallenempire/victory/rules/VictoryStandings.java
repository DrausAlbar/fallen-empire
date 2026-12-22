package com.microgames.fallenempire.victory.rules;

import java.util.List;

/**
 * Lo que una condición de victoria necesita saber de la partida: los puntos de cada imperio, la meta (0 = sin meta,
 * solo cuenta el final del tiempo) y si se ha acabado el tiempo.
 */
public record VictoryStandings(List<Score> scores, long pointsGoal, boolean timeUp) {

    public VictoryStandings {
        scores = List.copyOf(scores);
    }

    /** Puntos de un imperio. */
    public record Score(long empireId, long points) {
    }
}