package com.microgames.fallenempire.colony.rules;

import java.util.List;

import com.microgames.fallenempire.colony.catalog.ReserveKind;

/**
 * Hasta dónde se llena una reserva de infraestructura antes que el almacén (docs/almacenes.md): lo elige el jugador, en
 * ciclos de lo que gasta la población, entera o nada. Lo que pase del objetivo va al almacén; lo que ya no cabe en él vuelve
 * a la reserva hasta llenarla. Puro.
 */
public final class ReserveGoal {

    /** El almacén primero: a la reserva solo va lo que no cabe en él. */
    public static final int NONE = 0;
    /** La reserva entera antes que el almacén. */
    public static final int FULL = 1000;
    /** Ciclos con los que empieza una reserva de la población. */
    public static final int START_CYCLES = 3;

    private static final List<Integer> FOR_PEOPLE = List.of(NONE, 1, START_CYCLES, 6, 12, FULL);
    private static final List<Integer> OTHERS = List.of(NONE, FULL);

    private ReserveGoal() {
    }

    /** Los que se pueden elegir. */
    public static List<Integer> options(ReserveKind kind) {
        return kind.isForPeople() ? FOR_PEOPLE : OTHERS;
    }

    /** El de una reserva que el jugador no ha tocado. */
    public static int initial(ReserveKind kind) {
        return kind.isForPeople() ? START_CYCLES : FULL;
    }

    /** En unidades, sin pasar de la capacidad; {@code perCycle}: lo que gasta la población en un ciclo. */
    public static double units(int goal, double perCycle, long capacity) {
        return goal == FULL ? capacity : Math.min(capacity, goal * perCycle);
    }

    /** "No", "1 ciclo", "3 ciclos", "Entera". */
    public static String label(int goal) {
        return switch (goal) {
            case NONE -> "No";
            case FULL -> "Entera";
            case 1 -> "1 ciclo";
            default -> goal + " ciclos";
        };
    }
}
