package com.microgames.fallenempire.map.generation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.WeightTable;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Source;
import com.microgames.fallenempire.map.generation.Work.Body;
import com.microgames.fallenempire.map.generation.Work.District;
import com.microgames.fallenempire.map.generation.Work.Sys;

/**
 * Cada sistema tiene todos los recursos extraíbles (docs/plan-colonias.md 2.3). Si falta uno, primero se cambia una
 * fuente repetida de un tipo de distrito que pueda darlo, en el cuerpo más afín (más peso para ese recurso); si no hay
 * repetidas, se añade un distrito de ese tipo al cuerpo más afín (mejor uno donde ese tipo de distrito pueda salir). El
 * planeta natal no se toca.
 */
final class ResourceGuarantee {

    private ResourceGuarantee() {
    }

    static void ensure(PlaceCatalog c, Sys sys, Map<String, Integer> sectorRichness, Random rng) {
        for (Resource r : c.extractable()) {
            if (has(sys, r.getCode())) {
                continue;
            }
            String family = r.getFamily().getCode();
            List<DistrictKind> kinds = c.districts().stream()
                    .filter(k -> k.sourceFamilyCodes().contains(family)).toList();
            if (kinds.isEmpty() || sys.planets.isEmpty()) {
                continue; // el catálogo no lo permite: lo avisa PlaceCatalogCheck
            }
            if (!replaceRepeated(c, sys, r.getCode(), kinds, sectorRichness, rng)) {
                addDistrict(c, sys, r.getCode(), kinds.get(0), sectorRichness, rng);
            }
        }
    }

    /** Si el sistema tiene todos los recursos extraíbles. */
    static boolean complete(PlaceCatalog c, Sys sys) {
        return c.extractable().stream().allMatch(r -> has(sys, r.getCode()));
    }

    // ---------- Piezas ----------

    private static boolean replaceRepeated(PlaceCatalog c, Sys sys, String resource, List<DistrictKind> kinds,
                                           Map<String, Integer> sectorRichness, Random rng) {
        Map<String, Integer> counts = new HashMap<>();
        for (Body b : sys.bodies()) {
            b.districts.forEach(d -> d.sources.forEach(s -> counts.merge(s.resourceCode(), 1, Integer::sum)));
        }
        Body bestBody = null;
        District bestDistrict = null;
        int bestIndex = -1;
        double bestWeight = -1;
        for (Body b : sys.bodies()) {
            if (b.home) {
                continue;
            }
            double w = c.weight(WeightTable.PLANET_RESOURCES, b.typeCode, resource);
            for (District d : b.districts) {
                for (int i = 0; i < d.sources.size(); i++) {
                    Source s = d.sources.get(i);
                    boolean compatible = kinds.stream().anyMatch(k -> k.getCode().equals(s.kindCode()));
                    if (compatible && counts.get(s.resourceCode()) > 1 && w > bestWeight) {
                        bestBody = b;
                        bestDistrict = d;
                        bestIndex = i;
                        bestWeight = w;
                    }
                }
            }
        }
        if (bestDistrict == null) {
            return false;
        }
        String kind = bestDistrict.sources.get(bestIndex).kindCode();
        bestDistrict.sources.set(bestIndex, source(c, bestBody, kind, resource, sectorRichness, rng));
        return true;
    }

    private static void addDistrict(PlaceCatalog c, Sys sys, String resource, DistrictKind kind,
                                    Map<String, Integer> sectorRichness, Random rng) {
        Body best = null;
        double bestScore = -1;
        for (Body b : sys.bodies()) {
            if (b.home) {
                continue;
            }
            boolean natural = c.weight(WeightTable.PLANET_DISTRICTS, b.typeCode, kind.getCode()) > 0;
            double score = (natural ? 1000 : 0) + c.weight(WeightTable.PLANET_RESOURCES, b.typeCode, resource);
            if (score > bestScore) {
                best = b;
                bestScore = score;
            }
        }
        if (best == null) {
            return;
        }
        District d = new District();
        d.kinds.add(kind.getCode());
        d.sources.add(source(c, best, kind.getCode(), resource, sectorRichness, rng));
        best.districts.add(d);
    }

    private static Source source(PlaceCatalog c, Body body, String kind, String resource,
                                 Map<String, Integer> sectorRichness, Random rng) {
        Map<String, Integer> richness = BodyGenerator.richness(c, sectorRichness, body.traits);
        return SourcePicker.of(c, kind, resource, SourcePicker.percentFor(c, resource, richness), rng);
    }

    private static boolean has(Sys sys, String resource) {
        for (Body b : sys.bodies()) {
            for (District d : b.districts) {
                for (Source s : d.sources) {
                    if (s.resourceCode().equals(resource)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
