package com.microgames.fallenempire.victory.rules;

import java.util.List;

import com.microgames.fallenempire.game.entities.VictoryType;

/**
 * Victoria por puntos de sector, la principal del modo colonias: los sectores dominados dan puntos en cada pulso
 * (paso 9.3). Gana quien llega a la meta; si no hay meta o nadie llega, quien tenga más puntos al acabar el tiempo.
 * Un empate es una victoria compartida.
 */
public final class SectorPointsVictory implements VictoryCondition {

    @Override
    public VictoryType type() {
        return VictoryType.SECTOR_POINTS;
    }

    @Override
    public String name() {
        return "Puntos de sector";
    }

    @Override
    public String description() {
        return "Los sectores dominados dan puntos. Gana quien llega a la meta o, al acabar el tiempo, quien tenga "
                + "más puntos; un empate se comparte.";
    }

    @Override
    public String pendingStep() {
        return "9.3";
    }

    @Override
    public VictoryResult evaluate(VictoryStandings s) {
        if (s.scores().isEmpty()) {
            return VictoryResult.none();
        }
        long best = s.scores().stream().mapToLong(VictoryStandings.Score::points).max().orElse(0);
        if (s.pointsGoal() > 0 && best >= s.pointsGoal()) {
            return new VictoryResult(leaders(s, best), "Meta de " + s.pointsGoal() + " puntos alcanzada");
        }
        if (s.timeUp()) {
            return new VictoryResult(leaders(s, best), "Fin del tiempo: más puntos de sector");
        }
        return VictoryResult.none();
    }

    /** Los imperios con la puntuación máxima, por id. */
    private static List<Long> leaders(VictoryStandings s, long best) {
        return s.scores().stream().filter(x -> x.points() == best).map(VictoryStandings.Score::empireId).sorted()
                .toList();
    }
}