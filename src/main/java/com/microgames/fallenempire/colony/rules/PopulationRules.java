package com.microgames.fallenempire.colony.rules;

/**
 * Población de una colonia (docs/plan-colonias.md 4.4, P5f). Borrador, en constantes con nombre:
 * <ul>
 * <li>Capacidad: habitabilidad × distritos × {@link #HOUSING_PER_DISTRICT} más las viviendas y hábitats.</li>
 * <li>Con las necesidades básicas cubiertas crece (logística hacia la capacidad); sin ellas baja en proporción a lo
 * que falta; por encima de la capacidad, baja hacia ella.</li>
 * <li>Estabilidad: el confort sube el rendimiento de toda la producción.</li>
 * <li>Impuestos por pulso: por cada 1000 habitantes, una base más un extra con el lujo cubierto.</li>
 * <li>Trabajo: sin trabajadores para todos los puestos, la producción rinde en proporción.</li>
 * </ul>
 */
public final class PopulationRules {

    /** Habitantes de la colonia natal al nacer el imperio. */
    public static final double START_POPULATION = 300;
    public static final double HOUSING_PER_DISTRICT = 50;
    /** Crecimiento por pulso con las básicas cubiertas y la colonia vacía. */
    public static final double GROWTH_PER_PULSE = 0.002;
    /** Bajada por pulso sin ninguna necesidad básica cubierta. */
    public static final double DECLINE_PER_PULSE = 0.001;
    /** Parte del exceso sobre la capacidad que se pierde por pulso. */
    public static final double OVERCROWDING_LOSS = 0.05;
    /** Rendimiento sin confort; con todo el confort cubierto, 1. */
    public static final double BASE_STABILITY = 0.8;
    public static final double TAX_PER_1000 = 5;
    public static final double LUXURY_TAX_PER_1000 = 5;

    /** Lo que guarda el almacén de la colonia natal al nacer: agua y alimentos para empezar. */
    public static java.util.Map<String, Double> startStock() {
        java.util.Map<String, Double> out = new java.util.LinkedHashMap<>();
        out.put("RES000", 200.0);
        out.put("RES027", 200.0);
        return out;
    }

    private PopulationRules() {
    }

    public static double capacity(int habitabilityPercent, int districts, double fromBuildings) {
        return habitabilityPercent / 100.0 * districts * HOUSING_PER_DISTRICT + Math.max(0, fromBuildings);
    }

    /** Habitantes tras un pulso. */
    public static double next(double population, double capacity, double basicMet) {
        if (population <= 0) {
            return 0;
        }
        if (population > capacity) {
            return Math.max(capacity, population - (population - capacity) * OVERCROWDING_LOSS);
        }
        if (basicMet >= 1) {
            double room = capacity <= 0 ? 0 : 1 - population / capacity;
            return Math.min(capacity, population + population * GROWTH_PER_PULSE * room);
        }
        return Math.max(0, population - population * DECLINE_PER_PULSE * (1 - basicMet));
    }

    /** Lo que necesita la población por pulso de un recurso que consume {@code per1000} cada 1000 habitantes. */
    public static double demand(double population, double per1000) {
        return population / 1000 * per1000;
    }

    public static double stability(double comfortMet) {
        return BASE_STABILITY + (1 - BASE_STABILITY) * clamp(comfortMet);
    }

    public static double taxes(double population, double luxuryMet) {
        return population / 1000 * (TAX_PER_1000 + LUXURY_TAX_PER_1000 * clamp(luxuryMet));
    }

    /** Parte de los puestos cubierta (1 si no hay puestos). */
    public static double staffing(double population, double jobs) {
        return jobs <= 0 ? 1 : Math.min(1, population / jobs);
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }
}