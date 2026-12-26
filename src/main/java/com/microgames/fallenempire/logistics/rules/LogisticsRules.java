package com.microgames.fallenempire.logistics.rules;

import java.util.List;

import com.microgames.fallenempire.game.rules.ImperialCalendar;

/**
 * Reglas de las órdenes logísticas (docs/plan-colonias.md 6.5, paso 6.2): cuánto se carga en cada viaje, el cupo por
 * ciclo imperial y el grado de cumplimiento. Sin base de datos.
 */
public final class LogisticsRules {

    /** Órdenes de un imperio. */
    public static final int MAX_ORDERS = 30;
    public static final int MIN_PRIORITY = 1;
    public static final int MAX_PRIORITY = 5;
    public static final double MAX_PER_CYCLE = 10_000_000;
    /** Espacio de almacén que se puede asignar en el destino al crear una orden. */
    public static final List<Integer> ASSIGN_STEPS = List.of(100, 500, 1000);

    private LogisticsRules() {
    }

    /** Primer segundo del ciclo imperial en curso. */
    public static long cycleStart(long now) {
        return ImperialCalendar.cycle(now) * ImperialCalendar.CYCLE_SECONDS;
    }

    /**
     * Lo que se carga en un viaje: lo que cabe, lo que falta del cupo del ciclo y lo que hay en origen por encima del
     * mínimo que dejar. Nunca negativo.
     */
    public static double load(double capacity, double perCycle, double deliveredThisCycle, double stock, double keep) {
        double quota = Math.max(0, perCycle - deliveredThisCycle);
        double available = Math.max(0, stock - Math.max(0, keep));
        return Math.max(0, Math.min(capacity, Math.min(quota, available)));
    }

    /** Parte del cupo del ciclo ya entregada (0..1). */
    public static double fulfillment(double delivered, double perCycle) {
        return perCycle <= 0 ? 1 : Math.min(1, Math.max(0, delivered / perCycle));
    }

    /** Lo que puede mover la flota en un ciclo con viajes de ida y vuelta de esa duración (sin espera en los extremos). */
    public static double capacityPerCycle(double capacity, long oneWaySeconds) {
        if (oneWaySeconds <= 0) {
            return capacity * ImperialCalendar.CYCLE_SECONDS / 600.0;
        }
        return capacity * ImperialCalendar.CYCLE_SECONDS / (2.0 * oneWaySeconds);
    }
}