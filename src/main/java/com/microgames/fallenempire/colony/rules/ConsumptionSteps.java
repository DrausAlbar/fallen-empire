package com.microgames.fallenempire.colony.rules;

import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.economy.catalog.NeedTier;

/**
 * Escalera de consumo (decisión del usuario, 25-12-2026): cuánto gasta cada habitante según los grupos de población de su
 * colonia; las pequeñas gastan menos y las grandes más. Cada nivel de necesidad tiene la suya: la del confort empieza más
 * arriba que la de lo básico, y la del lujo más arriba aún y más empinada, así que solo a las colonias grandes les cuesta
 * atender el lujo. Los factores están por debajo de lo que rinde cubrir cada nivel ({@link StabilityRules}). Pura.
 */
public final class ConsumptionSteps {

    /** Un escalón: desde cuántos grupos y por cuánto multiplica el consumo del catálogo. */
    public record Step(int fromGroups, double factor) {
    }

    /** Los escalones de cada nivel, de menor a mayor. */
    private static final Map<NeedTier, List<Step>> STEPS = Map.of(
            NeedTier.BASIC, List.of(new Step(0, 0.5), new Step(10, 0.75), new Step(15, 1), new Step(20, 1.25)),
            NeedTier.COMFORT, List.of(new Step(0, 0.5), new Step(15, 0.75), new Step(20, 1), new Step(25, 1.25)),
            NeedTier.LUXURY, List.of(new Step(0, 0.5), new Step(20, 1), new Step(30, 1.5), new Step(40, 2)));

    private ConsumptionSteps() {
    }

    public static List<Step> of(NeedTier tier) {
        return STEPS.get(tier);
    }

    /** Por cuánto multiplica lo que consume de un recurso de ese nivel una colonia con esos habitantes. */
    public static double factor(double population, NeedTier tier) {
        int groups = Workforce.groupsOf(population);
        double out = 1;
        for (Step s : of(tier)) {
            if (groups >= s.fromGroups()) {
                out = s.factor();
            }
        }
        return out;
    }
}
