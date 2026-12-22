package com.microgames.fallenempire.strategic;

import org.springframework.stereotype.Service;

import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.entities.GameStatus;
import com.microgames.fallenempire.strategic.rules.PulseSchedule;

/**
 * Motor estratégico de una partida de colonias (docs/plan-colonias.md 5.2), dentro del tic de la partida y con ella
 * bloqueada: eventos y pulsos intercalados por instante. Antes de cada pulso se ejecutan los eventos hasta su
 * instante; después, los que queden hasta ahora.
 */
@Service
public class StrategicEngine {

    private final EventDispatcher events;
    private final PulseRunner pulses;

    public StrategicEngine(EventDispatcher events, PulseRunner pulses) {
        this.events = events;
        this.pulses = pulses;
    }

    /** Lo que se ha hecho en una pasada. */
    public record Pass(int events, int pulses) {
    }

    public Pass process(Game game, long gameSeconds) {
        if (!game.getColony().hasMap()) {
            return new Pass(0, 0);
        }
        StrategicClock clock = pulses.clock(game);
        int budget = EventDispatcher.MAX_EVENTS_PER_TICK;
        int doneEvents = 0;
        int donePulses = 0;
        while (donePulses < PulseSchedule.MAX_PULSES_PER_TICK) {
            long next = pulses.nextPulseAt(game, clock);
            if (next > gameSeconds) {
                break;
            }
            doneEvents += events.dispatchDue(game, next, budget - doneEvents);
            pulses.runNext(game, clock);
            donePulses++;
            if (game.getStatus() == GameStatus.FINISHED) {
                // La victoria (paso 9.3) ha terminado la partida: no hay más pulsos ni eventos.
                return new Pass(doneEvents, donePulses);
            }
        }
        long until = donePulses == PulseSchedule.MAX_PULSES_PER_TICK
                ? Math.min(gameSeconds, pulses.nextPulseAt(game, clock) - 1) : gameSeconds;
        doneEvents += events.dispatchDue(game, until, budget - doneEvents);
        return new Pass(doneEvents, donePulses);
    }
}