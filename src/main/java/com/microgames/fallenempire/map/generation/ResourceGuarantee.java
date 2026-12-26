package com.microgames.fallenempire.map.generation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

import com.microgames.fallenempire.economy.catalog.Resource;
import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.DistrictRules;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.catalog.WeightTable;
import com.microgames.fallenempire.map.generation.Work.Body;
import com.microgames.fallenempire.map.generation.Work.District;
import com.microgames.fallenempire.map.generation.Work.Sys;

/**
 * Cada sistema tiene todos los recursos extraíbles (docs/plan-colonias.md 2.3). Si falta uno, en el cuerpo más afín
 * (más peso para ese recurso) y sin tocar el planeta natal, por este orden: se cambia un yacimiento repetido de un
 * distrito cuyo terreno y clima puedan darlo (nunca el que impone una característica: la costa tiene siempre agua); si no, se añade en un
 * cupo libre de un distrito así; si tampoco, se añade un distrito de ese terreno a un cuerpo donde salga de
 * forma natural, con el clima en el que es más probable (o el de los polos, si le tocan y no los tiene). Lo que se
 * cultiva (vegetal, animal, productos agrícolas) no es un yacimiento y no cuenta. Nunca se pone un recurso en un tipo de
 * planeta donde pesa 0; si todos los del sistema son así, le falta.
 */
final class ResourceGuarantee {

    /** Peso de lo que no sale en un tipo de planeta (el oxígeno en un gaseoso): ahí tampoco se añade. */
    private static final double NEVER = 0;

    private ResourceGuarantee() {
    }

    /** Lo que falta: el recurso, su familia y los terrenos que pueden darlo. */
    private record Missing(String resource, String family, List<DistrictKind> kinds) {

        /** Si un distrito así puede tener un yacimiento de este recurso. */
        boolean fits(PlaceCatalog c, District d) {
            return kinds.stream().anyMatch(k -> k.getCode().equals(d.kindCode))
                    && !DistrictRules.blocks(c, d.zones, family);
        }
    }

    static void ensure(PlaceCatalog c, Sys sys, Map<String, Integer> sectorRichness, Random rng) {
        for (Resource r : c.extractable()) {
            if (has(sys, r.getCode())) {
                continue;
            }
            List<DistrictKind> kinds = c.districts().stream()
                    .filter(k -> DistrictRules.carries(c, k, r.getFamily().getCode())).toList();
            if (kinds.isEmpty() || sys.planets.isEmpty()) {
                continue; // el catálogo no lo permite: lo avisa PlaceCatalogCheck
            }
            Missing missing = new Missing(r.getCode(), r.getFamily().getCode(), kinds);
            if (!replaceRepeated(c, sys, missing, sectorRichness, rng)
                    && !fillFree(c, sys, missing, sectorRichness, rng)) {
                addDistrict(c, sys, missing, sectorRichness, rng);
            }
        }
    }

    /** Si el sistema tiene todos los recursos extraíbles. */
    static boolean complete(PlaceCatalog c, Sys sys) {
        return c.extractable().stream().allMatch(r -> has(sys, r.getCode()));
    }

    // ---------- Piezas ----------

    private static boolean replaceRepeated(PlaceCatalog c, Sys sys, Missing missing,
                                           Map<String, Integer> sectorRichness, Random rng) {
        Map<String, Integer> counts = new HashMap<>();
        for (Body b : sys.bodies()) {
            b.districts.forEach(d -> d.sources.forEach(s -> counts.merge(s.resourceCode(), 1, Integer::sum)));
        }
        Body bestBody = null;
        District bestDistrict = null;
        int bestIndex = -1;
        double bestWeight = NEVER;
        for (Body b : colonizable(sys)) {
            double w = c.weight(WeightTable.PLANET_RESOURCES, b.typeCode, missing.resource());
            for (District d : b.districts) {
                int index = w > bestWeight && missing.fits(c, d) ? repeated(c, d, counts) : -1;
                if (index >= 0) {
                    bestBody = b;
                    bestDistrict = d;
                    bestIndex = index;
                    bestWeight = w;
                }
            }
        }
        if (bestDistrict == null) {
            return false;
        }
        Deposits.replace(c, bestDistrict, bestIndex, missing.resource(), richness(c, bestBody, sectorRichness), rng);
        return true;
    }

    /** El primer yacimiento de un distrito que se repite en el sistema y no impone una característica (-1: ninguno). */
    private static int repeated(PlaceCatalog c, District d, Map<String, Integer> counts) {
        for (int i = 0; i < d.sources.size(); i++) {
            if (counts.get(d.sources.get(i).resourceCode()) > 1 && !Deposits.imposed(c, d, i)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean fillFree(PlaceCatalog c, Sys sys, Missing missing, Map<String, Integer> sectorRichness,
                                    Random rng) {
        Body bestBody = null;
        District bestDistrict = null;
        double bestWeight = NEVER;
        for (Body b : colonizable(sys)) {
            double w = c.weight(WeightTable.PLANET_RESOURCES, b.typeCode, missing.resource());
            for (District d : b.districts) {
                if (w > bestWeight && missing.fits(c, d) && !d.freeSlots().isEmpty()) {
                    bestBody = b;
                    bestDistrict = d;
                    bestWeight = w;
                }
            }
        }
        return bestDistrict != null
                && Deposits.add(c, bestDistrict, missing.resource(), richness(c, bestBody, sectorRichness), rng);
    }

    private static void addDistrict(PlaceCatalog c, Sys sys, Missing missing, Map<String, Integer> sectorRichness,
                                    Random rng) {
        Body best = null;
        DistrictKind bestKind = null;
        String bestClimate = "";
        double bestScore = NEVER;
        for (Body b : colonizable(sys)) {
            double score = c.weight(WeightTable.PLANET_RESOURCES, b.typeCode, missing.resource());
            for (DistrictKind k : missing.kinds()) {
                Optional<String> climate = score > bestScore ? naturalClimate(c, b, k, missing.family(), sys.starTypeCode)
                        : Optional.empty();
                if (climate.isPresent()) {
                    best = b;
                    bestKind = k;
                    bestClimate = climate.get();
                    bestScore = score;
                }
            }
        }
        if (best == null) {
            return;
        }
        District d = new District();
        d.kindCode = bestKind.getCode();
        DistrictRoller.ground(c, d, bestClimate);
        d.slots = DistrictRules.slots(c, d.kindCode, d.zones);
        Map<String, Integer> richness = richness(c, best, sectorRichness);
        Deposits.add(c, d, missing.resource(), richness, rng);
        Deposits.ensureFixed(c, d, richness, rng);
        Deposits.fillToMinimum(c, best, d, richness, rng);
        best.districts.add(d);
    }

    /**
     * El clima de ese cuerpo en el que ese terreno es más probable, entre los que admiten esa familia (vacío si ninguno). Si con un distrito más
     * el planeta ya es de los que tienen polos y no los tiene, solo vale el polar.
     */
    private static Optional<String> naturalClimate(PlaceCatalog c, Body b, DistrictKind k, String family,
                                                   String star) {
        Optional<String> pole = missingPole(c, b);
        String best = null;
        double bestShare = 0;
        for (Map.Entry<String, Double> e : DistrictRules.climates(c, b.typeCode, b.habitable,
                DistrictRoller.orbit(b), star).entrySet()) {
            double share = e.getValue()
                    * DistrictRules.terrains(c, b.typeCode, e.getKey()).getOrDefault(k.getCode(), 0.0);
            boolean blocked = DistrictRules.blocks(c, List.of(DistrictRules.climateOf(k, e.getKey())), family);
            if (!blocked && share > bestShare && pole.map(e.getKey()::equals).orElse(true)) {
                best = e.getKey();
                bestShare = share;
            }
        }
        return Optional.ofNullable(best);
    }

    private static Optional<String> missingPole(PlaceCatalog c, Body b) {
        return DistrictRules.polarClimate(c, b.typeCode, b.habitable, b.districts.size() + 1)
                .filter(polar -> b.districts.stream().noneMatch(d -> d.zones.contains(polar)));
    }

    /** Los planetas y lunas del sistema sin el natal, que es igual para todos. */
    private static List<Body> colonizable(Sys sys) {
        return sys.bodies().stream().filter(b -> !b.home).toList();
    }

    private static Map<String, Integer> richness(PlaceCatalog c, Body body, Map<String, Integer> sectorRichness) {
        return BodyGenerator.richness(c, sectorRichness, body.traits);
    }

    private static boolean has(Sys sys, String resource) {
        return sys.bodies().stream().flatMap(b -> b.districts.stream()).anyMatch(d -> Deposits.has(d, resource));
    }
}
