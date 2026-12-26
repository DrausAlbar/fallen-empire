package com.microgames.fallenempire.colony.rules;

/**
 * Estabilidad de una colonia (decisión del usuario, 25-12-2026): de 0 a {@link #MAX}, se guarda y cada pulso se acerca a
 * su rumbo ({@link #target}), así que un corte breve no castiga y caer es más rápido que remontar.
 * <ul>
 * <li>Básicas: con todas cubiertas, el rumbo es {@link #BASIC_POINTS}; si falta algo, 0, y cae según lo que falte.</li>
 * <li>Confort: hasta {@link #COMFORT_POINTS} más. Lujo: hasta {@link #LUXURY_POINTS} más, la zona de bonificación.</li>
 * <li>Cambia lo que rinde la producción ({@link #production}) y lo que crece la población ({@link #growth}); por debajo de
 * {@link #LEAVING_BELOW}, y solo si faltan básicas, la gente se marcha ({@link #leaving}).</li>
 * </ul>
 * Números de borrador. Pura.
 */
public final class StabilityRules {

    public static final double MAX = 100;
    /** Con la que nace una colonia: la de tener solo las básicas. */
    public static final double START = 50;

    public static final double BASIC_POINTS = 50;
    public static final double COMFORT_POINTS = 30;
    public static final double LUXURY_POINTS = 20;

    /** Lo que sube como mucho en un pulso. */
    public static final double RISE_PER_PULSE = 0.25;
    /** Lo que baja como mucho en un pulso (por falta de básicas, en proporción a lo que falta). */
    public static final double FALL_PER_PULSE = 0.5;

    /** Por debajo de esta la población no crece. */
    public static final double GROWS_FROM = 40;
    /** Por debajo de esta, si faltan básicas, la población se marcha. */
    public static final double LEAVING_BELOW = 20;
    /** Parte de la población que se marcha por pulso con estabilidad 0 y sin ninguna básica. */
    public static final double LEAVING_PER_PULSE = 0.01;

    /** Rendimiento de la producción: 80 % solo con básicas, 100 % con todo el confort y 110 % con todo el lujo. */
    private static final Curve PRODUCTION = new Curve(new double[] {0, BASIC_POINTS, BASIC_POINTS + COMFORT_POINTS, MAX},
            new double[] {0.5, 0.8, 1, 1.1});
    /** Por cuánto se multiplica el crecimiento desde {@link #GROWS_FROM}. */
    private static final Curve GROWTH = new Curve(
            new double[] {GROWS_FROM, BASIC_POINTS, BASIC_POINTS + COMFORT_POINTS, MAX}, new double[] {0.5, 1, 2, 2.5});

    private StabilityRules() {
    }

    /** Hacia dónde va, con esa parte cubierta (0 a 1) de cada nivel de necesidad. */
    public static double target(double basicMet, double comfortMet, double luxuryMet) {
        return basicMet < 1 ? 0 : BASIC_POINTS + COMFORT_POINTS * clamp(comfortMet) + LUXURY_POINTS * clamp(luxuryMet);
    }

    /** La estabilidad tras un pulso. */
    public static double next(double stability, double basicMet, double comfortMet, double luxuryMet) {
        double target = target(basicMet, comfortMet, luxuryMet);
        if (target >= stability) {
            return Math.min(target, stability + RISE_PER_PULSE);
        }
        double fall = basicMet < 1 ? FALL_PER_PULSE * (1 - clamp(basicMet)) : FALL_PER_PULSE;
        return Math.max(target, stability - fall);
    }

    /** Rendimiento de toda la producción de la colonia (1 = 100 %). */
    public static double production(double stability) {
        return PRODUCTION.at(stability);
    }

    /** Por cuánto se multiplica el crecimiento de la población. */
    public static double growth(double stability) {
        return stability < GROWS_FROM ? 0 : GROWTH.at(stability);
    }

    /** Parte de la población que se marcha en el pulso: más cuanto menos estabilidad y más básicas falten. */
    public static double leaving(double stability, double basicMet) {
        return LEAVING_PER_PULSE * clamp(1 - stability / LEAVING_BELOW) * (1 - clamp(basicMet));
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
