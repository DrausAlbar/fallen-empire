package com.microgames.fallenempire.colony.rules;

import java.util.Set;

import com.microgames.fallenempire.colony.catalog.ConstructionType;

/**
 * Qué se puede construir en una ranura (docs/plan-colonias.md 4.3): los tipos del distrito deciden qué va; un edificio
 * de extracción solo va donde está su fuente; una ranura ocupada solo admite subir de nivel su edificio. Coste y
 * tiempo de subir al nivel n: n × los del nivel 1.
 */
public final class BuildRules {

    private BuildRules() {
    }

    /**
     * Dónde se quiere construir: la posición (0 = orbital), los tipos del distrito natural y el edificio que saca su
     * fuente (vacío si no tiene).
     */
    public record Site(int position, Set<String> districtKinds, String sourceBuilding) {

        public boolean orbital() {
            return position == ColonyLayout.ORBITAL_POSITION;
        }
    }

    /** Lo que ya hay en la ranura: tipo y nivel; {@code null} si está libre. */
    public record Occupant(String typeCode, int level) {
    }

    /** Por qué ese tipo no va en ese sitio, o {@code null} si va. */
    public static String placeProblem(ConstructionType t, Site site) {
        if (site.orbital()) {
            return t.districtCodes().contains(ConstructionType.ORBITAL) ? null
                    : "Esto no se construye en el distrito orbital.";
        }
        boolean fits = t.districtCodes().contains(ConstructionType.ANY_DISTRICT)
                || t.districtCodes().stream().anyMatch(site.districtKinds()::contains);
        if (!fits) {
            return "Esto no se construye en este tipo de distrito.";
        }
        if (t.isExtraction() && !t.getProductionBuilding().equals(site.sourceBuilding())) {
            return "Este edificio solo va en un distrito con una fuente que pueda sacar.";
        }
        return null;
    }

    /** Nivel al que se construye en la ranura, o -1 si no se puede (ocupada por otro, o ya al máximo). */
    public static int targetLevel(ConstructionType t, Occupant occupant) {
        if (occupant == null) {
            return 1;
        }
        if (!occupant.typeCode().equals(t.getCode()) || occupant.level() >= t.getMaxLevel()) {
            return -1;
        }
        return occupant.level() + 1;
    }

    /** Por qué la ranura no admite la obra, o {@code null}. */
    public static String slotProblem(ConstructionType t, Occupant occupant) {
        if (targetLevel(t, occupant) > 0) {
            return null;
        }
        return occupant.typeCode().equals(t.getCode()) ? "Ya está al nivel máximo." : "Esa ranura está ocupada.";
    }

    public static long cost(ConstructionType t, int level) {
        return (long) t.getCostCredits() * level;
    }

    public static long seconds(ConstructionType t, int level) {
        return (long) t.getBuildSeconds() * level;
    }
}