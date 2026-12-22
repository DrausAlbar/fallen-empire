package com.microgames.fallenempire.game.rules;

/**
 * Calendario imperial del modo colonias (docs/plan-colonias.md 2.2, P8): lo único que ve el jugador del tiempo de una
 * partida de colonias. Por dentro todo sigue en segundos de juego; la velocidad de la partida decide cuánto dura en
 * tiempo real. Jornada = 3600 s de juego (a x1, una hora real); ciclo = 24 jornadas (a x1, un día real). La batalla
 * táctica sigue con sus UT.
 */
public final class ImperialCalendar {

    public static final long JORNADA_SECONDS = 3600;
    public static final int JORNADAS_PER_CYCLE = 24;
    public static final long CYCLE_SECONDS = JORNADA_SECONDS * JORNADAS_PER_CYCLE;

    private ImperialCalendar() {
    }

    /** Ciclo en curso, desde 1. */
    public static long cycle(long gameSeconds) {
        return Math.max(0, gameSeconds) / CYCLE_SECONDS + 1;
    }

    /** Jornada en curso dentro de su ciclo, de 1 a 24. */
    public static long jornada(long gameSeconds) {
        return Math.max(0, gameSeconds) % CYCLE_SECONDS / JORNADA_SECONDS + 1;
    }

    /** "Ciclo 3 · Jornada 12". */
    public static String date(long gameSeconds) {
        return "Ciclo " + cycle(gameSeconds) + " · Jornada " + jornada(gameSeconds);
    }

    /**
     * Una duración en ciclos y jornadas, redondeando hacia arriba a la jornada: "1 ciclo y 3 jornadas", "5 jornadas",
     * "2 ciclos". Lo que dura menos de una jornada: "menos de una jornada"; nada: "ya".
     */
    public static String duration(long seconds) {
        if (seconds <= 0) {
            return "ya";
        }
        if (seconds < JORNADA_SECONDS) {
            return "menos de una jornada";
        }
        long jornadas = (seconds + JORNADA_SECONDS - 1) / JORNADA_SECONDS;
        long cycles = jornadas / JORNADAS_PER_CYCLE;
        long rest = jornadas % JORNADAS_PER_CYCLE;
        String c = cycles == 0 ? "" : cycles + (cycles == 1 ? " ciclo" : " ciclos");
        String j = rest == 0 ? "" : rest + (rest == 1 ? " jornada" : " jornadas");
        return c.isEmpty() ? j : j.isEmpty() ? c : c + " y " + j;
    }

    /** Segundos de juego que dura una partida de tantos ciclos. */
    public static long cyclesToSeconds(int cycles) {
        return cycles * CYCLE_SECONDS;
    }
}