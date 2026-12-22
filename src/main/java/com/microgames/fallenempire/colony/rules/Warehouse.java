package com.microgames.fallenempire.colony.rules;

/**
 * Almacén de una colonia (docs/plan-colonias.md 6.3, paso 4.2): una capacidad total para todas sus mercancías (la base
 * más la de sus almacenes), compartida con sus subcolonias. Lo que no cabe se pierde.
 */
public final class Warehouse {

    /** Capacidad de toda colonia, sin almacenes. */
    public static final int BASE_CAPACITY = 10_000;

    private Warehouse() {
    }

    public static long capacity(long fromBuildings) {
        return BASE_CAPACITY + Math.max(0, fromBuildings);
    }

    /** Lo que cabe de {@code amount} con el almacén en {@code stored} de {@code capacity}. */
    public static double accepted(double stored, long capacity, double amount) {
        return Math.max(0, Math.min(amount, capacity - stored));
    }
}