package com.microgames.fallenempire.colony.catalog.seed;

import java.util.Map;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;

/**
 * Subida de los créditos × {@value #SCALE} (24-12-2026, decisión del usuario), para que cuenten frente a los precios
 * nuevos de las mercancías: el coste de cada construcción y lo que da el gobierno. En un catálogo ya cargado solo cambia
 * lo que sigue con el valor del borrador anterior; al ser distinto el nuevo, repetirlo no hace nada.
 */
final class ConstructionCreditScale {

    static final int SCALE = 10;

    /** Coste del nivel 1 en el borrador anterior, por código. */
    static final Map<String, Integer> OLD_COSTS = Map.ofEntries(
            Map.entry("CON01", 150), Map.entry("CON02", 200), Map.entry("CON03", 100), Map.entry("CON04", 500),
            Map.entry("CON05", 120), Map.entry("CON06", 150), Map.entry("CON07", 150), Map.entry("CON08", 120),
            Map.entry("CON09", 150), Map.entry("CON10", 100), Map.entry("CON11", 250), Map.entry("CON12", 250),
            Map.entry("CON13", 350), Map.entry("CON14", 250), Map.entry("CON15", 200), Map.entry("CON16", 300),
            Map.entry("CON17", 400), Map.entry("CON18", 600), Map.entry("CON19", 600), Map.entry("CON20", 400),
            Map.entry("CON21", 300), Map.entry("CON22", 800), Map.entry("CON23", 400), Map.entry("CON24", 500),
            Map.entry("CON25", 800), Map.entry("CON26", 1500), Map.entry("CON27", 400), Map.entry("CON28", 200),
            Map.entry("CON29", 250), Map.entry("CON30", 180), Map.entry("CON31", 160), Map.entry("CON32", 300),
            Map.entry("CON33", 250));
    static final int OLD_GOVERNMENT_CREDITS = 10;

    private ConstructionCreditScale() {
    }

    static void ensure(ConstructionTypeRepository repo) {
        for (ConstructionType t : repo.findAll()) {
            boolean cost = scaleCost(t);
            boolean income = scaleIncome(t);
            if (cost || income) {
                repo.save(t);
            }
        }
    }

    private static boolean scaleCost(ConstructionType t) {
        Integer old = OLD_COSTS.get(t.getCode());
        if (old == null || t.getCostCredits() != old) {
            return false;
        }
        t.setCostCredits(old * SCALE);
        return true;
    }

    private static boolean scaleIncome(ConstructionType t) {
        if (t.getKind() != ConstructionKind.LOCAL_GOVERNMENT || t.getCreditsPerLevel() != OLD_GOVERNMENT_CREDITS) {
            return false;
        }
        t.setCreditsPerLevel(OLD_GOVERNMENT_CREDITS * SCALE);
        return true;
    }
}
