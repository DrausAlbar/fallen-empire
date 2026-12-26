package com.microgames.fallenempire.economy.catalog.seed;

import java.util.List;
import java.util.Map;

import com.microgames.fallenempire.economy.catalog.NeedTier;
import com.microgames.fallenempire.economy.catalog.Resource;

/**
 * Borrador de las necesidades de la población (P5f): recurso → nivel y consumo por 1000 habitantes y pulso. Se da a los
 * recursos sin necesidad y a los que siguen con un borrador anterior: el de antes de los grupos de población y, en el
 * confort y el lujo, el de antes de abaratarlos (25-12-2026, decisión del usuario: que cubrirlos dé ganancias; el confort
 * consume 4 veces menos y el lujo, la mitad). Lo que haya cambiado el personal no se toca.
 */
final class NeedsBaseline {

    /** {@code previous}: los consumos de los borradores anteriores. */
    record Draft(NeedTier tier, double per1000, List<Double> previous) {
    }

    static final Map<String, Draft> NEEDS = Map.of(
            "RES000", new Draft(NeedTier.BASIC, 0.4, List.of(2.0)),            // agua
            "RES027", new Draft(NeedTier.BASIC, 0.4, List.of(2.0)),            // alimentos procesados
            "RES045", new Draft(NeedTier.COMFORT, 0.05, List.of(1.0, 0.2)),    // bienes de consumo
            "RES046", new Draft(NeedTier.COMFORT, 0.025, List.of(0.5, 0.1)),   // medicamentos
            "RES044", new Draft(NeedTier.COMFORT, 0.025, List.of(0.5, 0.1)),   // raciones
            "RES039", new Draft(NeedTier.LUXURY, 0.03, List.of(0.3, 0.06)),    // alimentos enriquecidos
            "RES047", new Draft(NeedTier.LUXURY, 0.005, List.of(0.05, 0.01)),  // naves y vehículos civiles
            "RES048", new Draft(NeedTier.LUXURY, 0.02, List.of(0.2, 0.04)));   // drogas recreativas

    private static final double EPSILON = 1e-9;

    private NeedsBaseline() {
    }

    /** Pone el borrador en ese recurso si le toca; dice si lo ha cambiado. */
    static boolean apply(Resource r) {
        Draft draft = NEEDS.get(r.getCode());
        if (draft == null || r.getNeedTier() != null && !isPrevious(r, draft)) {
            return false;
        }
        r.setNeedTier(draft.tier());
        r.setNeedPer1000(draft.per1000());
        return true;
    }

    private static boolean isPrevious(Resource r, Draft draft) {
        return r.getNeedTier() == draft.tier()
                && draft.previous().stream().anyMatch(p -> Math.abs(r.getNeedPer1000() - p) < EPSILON);
    }
}
