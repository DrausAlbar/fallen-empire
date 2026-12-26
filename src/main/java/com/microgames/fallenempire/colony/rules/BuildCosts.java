package com.microgames.fallenempire.colony.rules;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;

/**
 * Lo que cuesta y tarda subir un edificio a cada nivel y lo que paga de mantenimiento (docs/catalogo-edificios.md 1).
 * Todo sale del coste en créditos y del tiempo del nivel 1: los créditos y las mercancías suben con {@link #COST_CURVE},
 * el tiempo con {@link #TIME_GROWTH}, y las mercancías son cada vez más avanzadas ({@link #goodsMix}). Pura.
 */
public final class BuildCosts {

    /** Multiplicador del coste en cada nivel; por encima del último, × {@link #COST_GROWTH} por nivel. */
    private static final double[] COST_CURVE = {1, 1.8, 3.2, 5.8, 10.5};
    public static final double COST_GROWTH = 1.8;
    public static final double TIME_GROWTH = 1.5;
    /** Una unidad de mercancía por cada tantos créditos. */
    public static final double CREDITS_PER_GOOD = 100;
    /** Lo que tarda demoler un nivel, como parte de lo que tardó en construirse. Demoler no cuesta ni devuelve nada. */
    public static final double DEMOLITION_TIME = 0.5;
    /** Mantenimiento por nivel y pulso, como parte de los créditos del nivel 1. */
    public static final double UPKEEP_FRACTION = 0.002;

    /** El material básico: lo que piden los edificios de nivel 1. */
    public static final String METAL = "RES063";
    public static final String STEEL = "RES016";
    public static final String METAL_PLATES = "RES029";
    public static final String STRUCTURAL = "RES030";
    public static final String MECHANICAL_PARTS = "RES032";
    public static final String ELECTRICAL_PARTS = "RES033";

    /** Parte de las mercancías de un nivel que es de un recurso. */
    public record Share(String resource, double fraction) {
    }

    /** Mercancías de cada nivel (el último vale también para los siguientes). */
    private static final List<List<Share>> GOODS_BY_LEVEL = List.of(
            List.of(new Share(METAL, 1)),
            List.of(new Share(STEEL, 0.6), new Share(METAL_PLATES, 0.4)),
            List.of(new Share(METAL_PLATES, 0.5), new Share(STRUCTURAL, 0.5)),
            List.of(new Share(STRUCTURAL, 0.5), new Share(MECHANICAL_PARTS, 0.5)),
            List.of(new Share(MECHANICAL_PARTS, 0.5), new Share(ELECTRICAL_PARTS, 0.5)));

    private BuildCosts() {
    }

    public static double costFactor(int level) {
        int n = Math.max(1, level);
        return n <= COST_CURVE.length ? COST_CURVE[n - 1]
                : COST_CURVE[COST_CURVE.length - 1] * Math.pow(COST_GROWTH, n - COST_CURVE.length);
    }

    public static double timeFactor(int level) {
        return Math.pow(TIME_GROWTH, Math.max(1, level) - 1);
    }

    /** Créditos de subir a ese nivel. */
    public static long credits(ConstructionType t, int level) {
        return Math.round(t.getCostCredits() * costFactor(level));
    }

    /** Segundos de juego de subir a ese nivel. */
    public static long seconds(ConstructionType t, int level) {
        return Math.round(t.getBuildSeconds() * timeFactor(level));
    }

    /** Segundos de juego de demoler ese nivel. */
    public static long demolitionSeconds(ConstructionType t, int level) {
        return Math.max(1, Math.round(seconds(t, level) * DEMOLITION_TIME));
    }

    /** Mercancías de subir a ese nivel (recurso → cantidad), en orden; vacío si el edificio no cuesta créditos. */
    public static Map<String, Integer> goods(ConstructionType t, int level) {
        double total = credits(t, level) / CREDITS_PER_GOOD;
        Map<String, Integer> out = new LinkedHashMap<>();
        for (Share s : goodsMix(level)) {
            int q = (int) Math.round(total * s.fraction());
            if (q > 0) {
                out.put(s.resource(), q);
            }
        }
        return out;
    }

    public static List<Share> goodsMix(int level) {
        return GOODS_BY_LEVEL.get(Math.min(Math.max(1, level), GOODS_BY_LEVEL.size()) - 1);
    }

    /**
     * Mantenimiento por nivel y pulso: el escrito en su ficha o, si no tiene, {@link #UPKEEP_FRACTION} de su coste. El
     * gobierno local no paga (los créditos que da ya son netos).
     */
    public static double upkeepPerLevel(ConstructionType t) {
        return t.getUpkeep() != null ? t.getUpkeep() : automaticUpkeep(t);
    }

    public static double automaticUpkeep(ConstructionType t) {
        return t.getKind() == ConstructionKind.LOCAL_GOVERNMENT ? 0 : t.getCostCredits() * UPKEEP_FRACTION;
    }
}
