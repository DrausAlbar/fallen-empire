package com.microgames.fallenempire.strategic;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.engine.PulseStep;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.map.Galaxy;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.strategic.rules.PulseRandom;
import com.microgames.fallenempire.strategic.rules.PulseSchedule;

/**
 * El pulso estratégico (docs/plan-colonias.md 3.2): las piezas de cada etapa, en el orden fijo de las etapas y, dentro
 * de una etapa, por código, con el azar del pulso compartido.
 */
@Component
public class PulseRunner {

    private final StrategicClockRepository clocks;
    private final GalaxyRepository galaxies;
    private final List<PulseStep> steps;

    public PulseRunner(StrategicClockRepository clocks, GalaxyRepository galaxies, List<PulseStep> steps) {
        this.clocks = clocks;
        this.galaxies = galaxies;
        this.steps = ordered(steps);
    }

    /** Las piezas en su orden de ejecución; dos con el mismo código son un error. */
    static List<PulseStep> ordered(List<PulseStep> steps) {
        Set<String> codes = new HashSet<>();
        for (PulseStep s : steps) {
            if (!codes.add(s.code())) {
                throw new IllegalStateException("Dos piezas del pulso con el código " + s.code());
            }
        }
        return steps.stream().sorted(Comparator.comparing((PulseStep s) -> s.stage()).thenComparing(PulseStep::code))
                .toList();
    }

    public List<PulseStep> steps() {
        return steps;
    }

    /** El reloj del motor de la partida (lo crea la primera vez). */
    public StrategicClock clock(Game game) {
        return clocks.findByGameId(game.getId()).orElseGet(() -> clocks.save(new StrategicClock(game)));
    }

    /** Instante del siguiente pulso. */
    public long nextPulseAt(Game game, StrategicClock clock) {
        return PulseSchedule.pulseAt(clock.getPulsesDone() + 1, game.getColony().getPulseSeconds());
    }

    /** Hace el siguiente pulso. */
    public void runNext(Game game, StrategicClock clock) {
        long pulse = clock.getPulsesDone() + 1;
        long seed = galaxies.findByGameId(game.getId()).map(Galaxy::getSeed).orElse(0L);
        PulseContext ctx = new PulseContext(game, pulse,
                PulseSchedule.pulseAt(pulse, game.getColony().getPulseSeconds()), PulseRandom.forPulse(seed, pulse));
        for (PulseStep s : steps) {
            s.run(ctx);
        }
        clock.setPulsesDone(pulse);
    }
}