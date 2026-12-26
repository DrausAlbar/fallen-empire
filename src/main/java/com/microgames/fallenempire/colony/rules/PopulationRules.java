package com.microgames.fallenempire.colony.rules;

import com.microgames.fallenempire.economy.catalog.NeedTier;

/**
 * Población de una colonia (docs/plan-colonias.md 4.4, P5f). Borrador, en constantes con nombre:
 * <ul>
 * <li>Capacidad: {@link #HOUSING_PER_DISTRICT} por distrito si el planeta es habitable, más las viviendas y hábitats.</li>
 * <li>Con las necesidades básicas cubiertas crece (logística hacia la capacidad) tanto como deje la estabilidad
 * ({@link StabilityRules}); sin ellas y con la estabilidad por los suelos, se marcha; por encima de la capacidad, baja
 * hacia ella. Nunca quedan menos de {@link #MIN_POPULATION}: por ahora las colonias no mueren.</li>
 * <li>Las necesidades se consumen según una escalera por grupos ({@link ConsumptionSteps}).</li>
 * <li>Impuestos por pulso: por cada grupo de población, una base más un extra con el lujo cubierto.</li>
 * </ul>
 * La población crece habitante a habitante; trabaja por grupos ({@link Workforce}).
 */
public final class PopulationRules {

    /** Habitantes de la colonia natal al nacer el imperio. */
    public static final double START_POPULATION = 1500;
    /** Los habitantes que tiene como mínimo toda colonia, quepan o no: 5 grupos. */
    public static final double MIN_POPULATION = 5 * Workforce.GROUP_SIZE;
    public static final double HOUSING_PER_DISTRICT = 250;
    /** Crecimiento por pulso con las básicas cubiertas, la colonia vacía y la estabilidad de tener solo las básicas. */
    public static final double GROWTH_PER_PULSE = 0.002;
    /** Parte del exceso sobre la capacidad que se pierde por pulso. */
    public static final double OVERCROWDING_LOSS = 0.05;
    /** Impuestos de un grupo de población ({@link Workforce#GROUP_SIZE}) en un pulso, y el extra con todo el lujo: bastante
     * para que completarlo compense también en las colonias grandes, que gastan más ({@link ConsumptionSteps}). */
    public static final double TAX_PER_GROUP = 1;
    public static final double LUXURY_TAX_PER_GROUP = 3;

    /** Lo que se multiplicó la población al pasar a los grupos (24-12-2026): ver {@code Colony.ensurePopulationScale}. */
    public static final int GROUPS_SCALE = 5;

    /** Metal con el que nace la natal: sus primeros edificios lo piden antes de que pueda fabricarlo. */
    public static final double START_METAL = 150;

    /** Espacio de almacén que una colonia trae asignado para cada mercancía con la que nace la natal. */
    public static final int START_LIMIT = 300;

    /** Lo que guarda el almacén de la colonia natal al nacer: agua, alimentos y metal para empezar. */
    public static java.util.Map<String, Double> startStock() {
        java.util.Map<String, Double> out = new java.util.LinkedHashMap<>();
        out.put("RES000", 200.0);
        out.put("RES027", 200.0);
        out.put(BuildCosts.METAL, START_METAL);
        return out;
    }

    private PopulationRules() {
    }

    /** La gente que cabe: en un planeta no habitable, solo la de los edificios. */
    public static double capacity(boolean habitable, int districts, double fromBuildings) {
        return (habitable ? districts * HOUSING_PER_DISTRICT : 0) + Math.max(0, fromBuildings);
    }

    /** Los que tiene una colonia al fundarse con esos colonos: al menos {@link #MIN_POPULATION}. */
    public static double founders(double settlers) {
        return Math.max(MIN_POPULATION, settlers);
    }

    /** Lo mismo según el planeta: en uno no habitable solo se queda el mínimo, en su distrito orbital. */
    public static double founders(double settlers, boolean habitable) {
        return habitable ? founders(settlers) : MIN_POPULATION;
    }

    /** Habitantes tras un pulso, con esa estabilidad y esa parte de las básicas cubierta. */
    public static double next(double population, double capacity, double basicMet, double stability) {
        return Math.max(MIN_POPULATION, unbounded(population, capacity, basicMet, stability));
    }

    private static double unbounded(double population, double capacity, double basicMet, double stability) {
        double left = population * (1 - StabilityRules.leaving(stability, basicMet));
        if (left > capacity) {
            return Math.max(capacity, left - (left - capacity) * OVERCROWDING_LOSS);
        }
        if (basicMet < 1 || capacity <= 0) {
            return left;
        }
        return Math.min(capacity, population + population * GROWTH_PER_PULSE * StabilityRules.growth(stability)
                * (1 - population / capacity));
    }

    /** Lo que necesita la población por pulso de un recurso de ese nivel que consume {@code per1000} cada 1000 habitantes. */
    public static double demand(double population, double per1000, NeedTier tier) {
        return population / 1000 * per1000 * ConsumptionSteps.factor(population, tier);
    }

    public static double taxes(double population, double luxuryMet) {
        return population / Workforce.GROUP_SIZE * (TAX_PER_GROUP + LUXURY_TAX_PER_GROUP * clamp(luxuryMet));
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }
}