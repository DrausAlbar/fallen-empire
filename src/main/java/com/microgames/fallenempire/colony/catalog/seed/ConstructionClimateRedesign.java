package com.microgames.fallenempire.colony.catalog.seed;

import java.util.List;
import java.util.Set;

import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.colony.catalog.ConstructionTypeRepository;

/**
 * Pasa un catálogo de construcciones ya cargado a los climas y terrenos de diciembre de 2026 (docs/diseno-distritos.md):
 * la granja, también en bosques y en clima tropical; la industria pesada, también en dunas y cráteres; la planta de
 * deshielo (y no el pozo), también en clima glacial; la planta atmosférica, también en clima tropical. Solo cambia las
 * listas que siguen siendo las del borrador anterior; al ser distintas las nuevas, repetirlo no hace nada.
 */
final class ConstructionClimateRedesign {

    private static final String OLD_HEAVY = "TER01,TER04,TER05,TER06,TER07";
    private static final String OLD_HEAVY_ORBITAL = OLD_HEAVY + "," + ConstructionType.ORBITAL;
    private static final String OLD_FARM_TERRAINS = "TER01,TER02,TER04";
    private static final String OLD_FARM_CLIMATES = "ZON01,ZON02";
    private static final String OLD_FARM_NOTES = "Vegetal, ganado y productos agrícolas al aire libre: solo en planetas "
            + "habitables y con clima templado o árido.";
    private static final String OLD_ATMOSPHERIC_ZONES = "ZON01";
    private static final String OLD_ATMOSPHERIC_NOTES = "Separa el aire en nitrógeno y oxígeno: solo en clima templado "
            + "(atmósfera respirable).";
    /** Los climas helados de antes: los pide la planta de deshielo y los excluye el pozo. */
    private static final String OLD_ICE = ConstructionVariantsBaseline.FROZEN + "," + ConstructionVariantsBaseline.AIRLESS;
    private static final String ICE = OLD_ICE + "," + ConstructionVariantsBaseline.GLACIAL;

    private ConstructionClimateRedesign() {
    }

    static void ensure(ConstructionTypeRepository types) {
        for (ConstructionType t : types.findAll()) {
            boolean changed = heavy(t) | farm(t) | atmospheric(t) | water(t);
            if (changed) {
                types.save(t);
            }
        }
    }

    private static boolean heavy(ConstructionType t) {
        if (same(t.districtCodes(), OLD_HEAVY) || same(t.districtCodes(), OLD_HEAVY_ORBITAL)) {
            t.setDistricts(ConstructionCatalogBaseline.HEAVY);
            return true;
        }
        return false;
    }

    private static boolean farm(ConstructionType t) {
        if (!t.isOpenAir()) {
            return false;
        }
        boolean terrains = same(t.districtCodes(), OLD_FARM_TERRAINS);
        boolean climates = same(t.requiredZoneCodes(), OLD_FARM_CLIMATES);
        if (terrains) {
            t.setDistricts(ConstructionCatalogBaseline.FARM_TERRAINS);
        }
        if (climates) {
            t.setRequiredZones(ConstructionCatalogBaseline.FARM_CLIMATES);
        }
        return notes(t, OLD_FARM_NOTES, ConstructionCatalogBaseline.FARM_NOTES) || terrains || climates;
    }

    private static boolean atmospheric(ConstructionType t) {
        if (!ConstructionCatalogBaseline.ATMOSPHERIC_BUILDING.equals(t.getProductionBuilding())
                || !same(t.requiredZoneCodes(), OLD_ATMOSPHERIC_ZONES)) {
            return false;
        }
        t.setRequiredZones(ConstructionCatalogBaseline.ATMOSPHERIC_ZONES);
        notes(t, OLD_ATMOSPHERIC_NOTES, ConstructionCatalogBaseline.ATMOSPHERIC_NOTES);
        return true;
    }

    /** En clima glacial el agua también es hielo. */
    private static boolean water(ConstructionType t) {
        if (!ConstructionVariantsBaseline.WATER_BUILDING.equals(t.getProductionBuilding())) {
            return false;
        }
        if (same(t.excludedZoneCodes(), OLD_ICE)) {
            t.setExcludedZones(ICE);
            return true;
        }
        if (same(t.requiredZoneCodes(), OLD_ICE)) {
            t.setRequiredZones(ICE);
            return true;
        }
        return false;
    }

    private static boolean notes(ConstructionType t, String before, String after) {
        if (!before.equals(t.getNotes())) {
            return false;
        }
        t.setNotes(after);
        return true;
    }

    private static boolean same(List<String> codes, String csv) {
        return Set.copyOf(codes).equals(Set.of(csv.split(",")));
    }
}
