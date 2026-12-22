package com.microgames.fallenempire.game.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ImperialCalendarTest {

    private static final long J = ImperialCalendar.JORNADA_SECONDS;
    private static final long C = ImperialCalendar.CYCLE_SECONDS;

    @Test
    void datesStartAtCycleOneJornadaOne() {
        assertEquals("Ciclo 1 · Jornada 1", ImperialCalendar.date(0));
        assertEquals("Ciclo 1 · Jornada 1", ImperialCalendar.date(J - 1));
        assertEquals("Ciclo 1 · Jornada 2", ImperialCalendar.date(J));
        assertEquals("Ciclo 1 · Jornada 24", ImperialCalendar.date(C - 1));
        assertEquals("Ciclo 3 · Jornada 12", ImperialCalendar.date(2 * C + 11 * J + 5));
    }

    @Test
    void durationsInCyclesAndJornadasRoundingUp() {
        assertEquals("ya", ImperialCalendar.duration(0));
        assertEquals("menos de una jornada", ImperialCalendar.duration(J - 1));
        assertEquals("1 jornada", ImperialCalendar.duration(J));
        assertEquals("2 jornadas", ImperialCalendar.duration(J + 1));
        assertEquals("1 ciclo", ImperialCalendar.duration(C));
        assertEquals("1 ciclo y 3 jornadas", ImperialCalendar.duration(C + 3 * J));
        assertEquals("2 ciclos y 1 jornada", ImperialCalendar.duration(2 * C + J));
    }

    @Test
    void aStandardGameLastsFourteenCycles() {
        assertEquals(14 * 24 * 3600L, ImperialCalendar.cyclesToSeconds(ColonyRules.STANDARD_DURATION_CYCLES));
    }
}