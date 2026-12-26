package com.microgames.fallenempire.map.generation;

import java.util.List;
import java.util.Map;
import java.util.Random;

import com.microgames.fallenempire.map.catalog.DistrictKind;
import com.microgames.fallenempire.map.catalog.DistrictRules;
import com.microgames.fallenempire.map.catalog.PlaceCatalog;
import com.microgames.fallenempire.map.generation.Work.Body;
import com.microgames.fallenempire.map.generation.Work.District;

/**
 * Los yacimientos de un distrito (docs/diseno-distritos.md 4.4): cuántos (entre el mínimo y el máximo de su terreno,
 * nunca más que cupos), en qué cupos (al azar, uno por cupo) y de qué ({@link SourcePicker}). Una característica puede
 * imponer que al menos uno sea de un recurso (la costa, agua).
 */
final class Deposits {

    private Deposits() {
    }

    /** Los yacimientos de un distrito con su terreno, sus características y sus cupos ya puestos. */
    static void roll(PlaceCatalog c, Body body, District d, Map<String, Integer> richness, Random rng) {
        DistrictKind terrain = c.district(d.kindCode).orElseThrow();
        fillTo(c, body, d, Picks.between(DistrictRules.minDeposits(terrain, d.slots),
                DistrictRules.maxDeposits(terrain, d.slots), rng), richness, rng);
        ensureFixed(c, d, richness, rng);
    }

    /** Completa un distrito que ya trae alguno hasta el mínimo de su terreno. */
    static void fillToMinimum(PlaceCatalog c, Body body, District d, Map<String, Integer> richness, Random rng) {
        fillTo(c, body, d, DistrictRules.minDeposits(c.district(d.kindCode).orElseThrow(), d.slots), richness, rng);
    }

    private static void fillTo(PlaceCatalog c, Body body, District d, int count, Map<String, Integer> richness,
                               Random rng) {
        for (int i = d.sources.size(); i < count; i++) {
            String resource = SourcePicker.resource(c, body.typeCode, d.kindCode, d.zones, rng);
            if (resource != null) {
                add(c, d, resource, richness, rng);
            }
        }
    }

    /** Pone un yacimiento de ese recurso en un cupo libre al azar; false si no queda ninguno. */
    static boolean add(PlaceCatalog c, District d, String resource, Map<String, Integer> richness, Random rng) {
        List<Integer> free = d.freeSlots();
        if (free.isEmpty()) {
            return false;
        }
        d.sources.add(SourcePicker.of(c, free.get(rng.nextInt(free.size())), d.kindCode, resource,
                SourcePicker.percentFor(c, resource, richness), rng));
        return true;
    }

    /** Cambia el yacimiento de esa posición de la lista por uno del recurso, en el mismo cupo. */
    static void replace(PlaceCatalog c, District d, int index, String resource, Map<String, Integer> richness,
                        Random rng) {
        d.sources.set(index, SourcePicker.of(c, d.sources.get(index).slot(), d.kindCode, resource,
                SourcePicker.percentFor(c, resource, richness), rng));
    }

    /** Si sus características imponen un recurso y no ha salido: uno más, o en lugar del último si no caben. */
    static void ensureFixed(PlaceCatalog c, District d, Map<String, Integer> richness, Random rng) {
        String fixed = DistrictRules.fixedDeposit(c, d.zones);
        if (fixed.isEmpty() || has(d, fixed)) {
            return;
        }
        int max = DistrictRules.maxDeposits(c.district(d.kindCode).orElseThrow(), d.slots);
        if (d.sources.isEmpty() || d.sources.size() < max) {
            add(c, d, fixed, richness, rng);
        } else {
            replace(c, d, d.sources.size() - 1, fixed, richness, rng);
        }
    }

    static boolean has(District d, String resource) {
        return d.sources.stream().anyMatch(s -> s.resourceCode().equals(resource));
    }

    /** Si ese yacimiento es el único que cumple lo que imponen las características de su distrito. */
    static boolean imposed(PlaceCatalog c, District d, int index) {
        String fixed = DistrictRules.fixedDeposit(c, d.zones);
        return d.sources.get(index).resourceCode().equals(fixed)
                && d.sources.stream().filter(s -> s.resourceCode().equals(fixed)).count() == 1;
    }
}
