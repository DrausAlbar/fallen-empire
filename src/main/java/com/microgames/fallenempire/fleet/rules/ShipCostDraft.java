package com.microgames.fallenempire.fleet.rules;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Borrador del coste estratégico de una clase de nave (docs/plan-colonias.md 5.1, P5e): todo proporcional a su valor
 * (ShipValue). Las militares cuestan placas, blindajes, armas, láser, escudos, propulsores, sensores y computadoras; las
 * civiles (cargueros, nave colonia), placas, piezas mecánicas, componentes y propulsores. Solo es el punto de partida:
 * cada clase se edita en la herramienta (Flotas → Coste de naves).
 */
public final class ShipCostDraft {

    /** Unidades de mercancía por punto de valor (un crucero de valor ~2300 pide ~115 unidades). */
    public static final double GOODS_PER_VALUE = 0.05;
    /** Segundos de juego de construcción por punto de valor, con un astillero de nivel 1. */
    public static final double SECONDS_PER_VALUE = 8;
    /** Lo mínimo que tarda una nave. */
    public static final int MIN_BUILD_SECONDS = 3600;
    /** Créditos por punto de valor. */
    public static final double CREDITS_PER_VALUE = 5;
    /** Mantenimiento en créditos por punto de valor y pulso. */
    public static final double UPKEEP_PER_VALUE = 0.002;
    /** Los del borrador anterior a la subida de créditos × 10 (24-12-2026): con ellos se reconoce lo no editado. */
    static final double OLD_CREDITS_PER_VALUE = 0.5;
    static final double OLD_UPKEEP_PER_VALUE = 0.0002;

    /** Reparto de las mercancías de una nave militar (suma 1). */
    public static final Map<String, Double> MILITARY = shares(
            "RES031", 0.25,   // placas de naves
            "RES054", 0.15,   // blindajes
            "RES052", 0.15,   // armas de naves
            "RES051", 0.10,   // sistemas de láser
            "RES053", 0.10,   // emisores de escudo
            "RES056", 0.10,   // propulsores
            "RES057", 0.075,  // sensores
            "RES058", 0.075); // computadoras

    /** Reparto de las mercancías de una nave civil (suma 1). */
    public static final Map<String, Double> CIVIL = shares(
            "RES031", 0.40,   // placas de naves
            "RES032", 0.25,   // piezas mecánicas
            "RES033", 0.20,   // componentes eléctricos
            "RES056", 0.15);  // propulsores

    private ShipCostDraft() {
    }

    public record Draft(int buildSeconds, int credits, double upkeep, Map<String, Integer> inputs) {
    }

    public static Draft of(double value, boolean civil) {
        double v = Math.max(0, value);
        Map<String, Integer> inputs = new LinkedHashMap<>();
        (civil ? CIVIL : MILITARY).forEach((code, share) ->
                inputs.put(code, (int) Math.max(1, Math.round(v * GOODS_PER_VALUE * share))));
        int seconds = (int) Math.max(MIN_BUILD_SECONDS, Math.round(v * SECONDS_PER_VALUE));
        return new Draft(seconds, credits(v, CREDITS_PER_VALUE), upkeep(v, UPKEEP_PER_VALUE), inputs);
    }

    /** Créditos del borrador anterior de una nave de ese valor. */
    public static int oldCredits(double value) {
        return credits(Math.max(0, value), OLD_CREDITS_PER_VALUE);
    }

    /** Mantenimiento del borrador anterior de una nave de ese valor. */
    public static double oldUpkeep(double value) {
        return upkeep(Math.max(0, value), OLD_UPKEEP_PER_VALUE);
    }

    private static int credits(double value, double perValue) {
        return (int) Math.round(value * perValue);
    }

    private static double upkeep(double value, double perValue) {
        return Math.round(value * perValue * 100) / 100.0;
    }

    private static Map<String, Double> shares(Object... pairs) {
        Map<String, Double> out = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            out.put((String) pairs[i], ((Number) pairs[i + 1]).doubleValue());
        }
        return Collections.unmodifiableMap(out);
    }
}