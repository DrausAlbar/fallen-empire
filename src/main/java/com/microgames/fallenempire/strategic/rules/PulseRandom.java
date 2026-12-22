package com.microgames.fallenempire.strategic.rules;

import java.util.Random;

/**
 * Azar del pulso (docs/plan-colonias.md 3.3): un único {@code Random} por pulso, sacado de la semilla de la galaxia y
 * el número del pulso, como el del turno de batalla. Lo comparten todas las etapas del pulso, en su orden: el mismo
 * mapa y los mismos pulsos dan siempre el mismo resultado.
 */
public final class PulseRandom {

    private PulseRandom() {
    }

    public static long seed(long galaxySeed, long pulse) {
        return galaxySeed * 1_000_003L + pulse;
    }

    public static Random forPulse(long galaxySeed, long pulse) {
        return new Random(seed(galaxySeed, pulse));
    }
}