package com.microgames.fallenempire.strategic.rules;

/**
 * Cuándo toca cada pulso estratégico (docs/plan-colonias.md 5.2): el pulso n (desde 1) ocurre en
 * {@code n × intervalo} segundos de juego. Si la partida va atrasada (servidor parado), se recuperan los pendientes
 * con un tope por tic; el resto, en los tics siguientes.
 */
public final class PulseSchedule {

    /** Pulsos que se recuperan como mucho en un tic. */
    public static final int MAX_PULSES_PER_TICK = 12;

    private PulseSchedule() {
    }

    /** Instante del pulso n. */
    public static long pulseAt(long pulse, long intervalSeconds) {
        return pulse * intervalSeconds;
    }

    /** Pulsos vencidos y aún sin hacer en el instante gameSeconds (sin tope). */
    public static long due(long pulsesDone, long intervalSeconds, long gameSeconds) {
        if (intervalSeconds <= 0 || gameSeconds < 0) {
            return 0;
        }
        return Math.max(0, gameSeconds / intervalSeconds - pulsesDone);
    }

    /** Pulsos que se hacen en este tic: los vencidos, con el tope. */
    public static int toRun(long pulsesDone, long intervalSeconds, long gameSeconds) {
        return (int) Math.min(MAX_PULSES_PER_TICK, due(pulsesDone, intervalSeconds, gameSeconds));
    }
}