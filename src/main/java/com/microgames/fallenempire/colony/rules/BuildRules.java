package com.microgames.fallenempire.colony.rules;

import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.colony.catalog.ConstructionType;
import com.microgames.fallenempire.map.catalog.Urbanizability;

/**
 * Qué se puede construir en una ranura (docs/plan-colonias.md 4.3): el terreno del distrito decide qué va; un edificio
 * puede pedir o no admitir climas, características o terrenos; las viviendas, los hábitats y los edificios políticos piden
 * una urbanizabilidad mínima (la industria no la mira); los de aire libre, un clima habitable; uno que sustituye a otro, que
 * ese no quepa; un edificio de extracción
 * solo va en la ranura de un yacimiento que pueda sacar (los demás también caben en ella: lo tapan); una ranura ocupada solo admite subir de nivel su edificio, y
 * ningún edificio supera el nivel del centro de gobierno de su colonia. Lo que cuesta y tarda: {@link BuildCosts}.
 */
public final class BuildRules {

    /** El distrito no tiene ninguno de los climas, características o terrenos que pide el edificio. */
    public static final String NO_ZONE = "Este distrito no tiene el clima o la característica que pide este edificio.";
    public static final String EXCLUDED_ZONE = "Este edificio no se construye con el clima o las características de este "
            + "distrito.";
    /** Al aire libre no se cultiva ni se cría en un clima de planeta no habitable. */
    public static final String NO_OPEN_AIR = "En este clima no se cultiva ni se cría al aire libre: hace falta un "
            + "edificio cerrado.";
    /** Un edificio de extracción fuera de su yacimiento. */
    public static final String NO_DEPOSIT = "Este edificio solo va en un espacio con un yacimiento que pueda sacar.";

    /** Un extractor que saca su recurso del entorno, encima de un yacimiento. */
    public static final String ON_DEPOSIT = "Este edificio saca su recurso del entorno: va en un espacio sin yacimiento.";

    /** Ya hay uno de esa clase única en la colonia. */
    public static final String ONE_PER_COLONY = "La colonia ya tiene uno: solo se puede subir de nivel.";
    /** Ya hay uno de esa clase única en el distrito. */
    public static final String ONE_PER_DISTRICT = "Este distrito ya tiene uno.";
    /** Lo que no se puede demoler ({@link ConstructionKind#demolishable}). */
    public static final String NOT_DEMOLISHABLE = "Este edificio no se puede demoler.";

    private BuildRules() {
    }

    /**
     * Dónde se quiere construir: la posición (0 = orbital), el terreno del distrito natural (vacío en el orbital), su
     * clima y sus características, el edificio que saca el yacimiento de la ranura (vacío si no tiene), sus cupos de
     * edificio, su urbanizabilidad y si en su clima se vive al aire libre.
     */
    public record Site(int position, String districtKind, Set<String> zones, String sourceBuilding, int slots,
                       Urbanizability urbanizability, boolean openAir) {

        /** Un sitio sin límites para vivir en él (el orbital). */
        public Site(int position, String districtKind, Set<String> zones, String sourceBuilding, int slots) {
            this(position, districtKind, zones, sourceBuilding, slots, Urbanizability.HIGH, true);
        }

        /** El mismo distrito, en una ranura con el yacimiento que saca ese edificio (vacío: sin yacimiento). */
        public Site withDeposit(String building) {
            return new Site(position, districtKind, zones, building, slots, urbanizability, openAir);
        }

        /** Si tiene ese clima, esa característica o ese terreno. */
        boolean has(String code) {
            return zones.contains(code) || districtKind.equals(code);
        }

        /** Todo lo que puede cambiar lo que rinde un edificio: clima, características y terreno (vacío en el orbital). */
        public Set<String> traits() {
            Set<String> out = new LinkedHashSet<>(zones);
            if (!districtKind.isEmpty()) {
                out.add(districtKind);
            }
            return out;
        }

        public boolean orbital() {
            return position == ColonyLayout.ORBITAL_POSITION;
        }

        /** Si la ranura existe en este sitio (1..cupos). */
        public boolean hasSlot(int slot) {
            return slot >= 1 && slot <= slots;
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
                || t.districtCodes().contains(site.districtKind());
        if (!fits) {
            return "Esto no se construye en este terreno.";
        }
        List<String> zones = t.requiredZoneCodes();
        if (!zones.isEmpty() && zones.stream().noneMatch(site::has)) {
            return NO_ZONE;
        }
        if (t.excludedZoneCodes().stream().anyMatch(site::has)) {
            return EXCLUDED_ZONE;
        }
        if (!site.urbanizability().atLeast(t.getKind().minUrbanizability())) {
            return urbanizabilityProblem(t.getKind().minUrbanizability(), site.urbanizability());
        }
        if (t.isOpenAir() && !site.openAir()) {
            return NO_OPEN_AIR;
        }
        return t.isExtraction() ? depositProblem(t, site) : null;
    }

    /**
     * Un edificio que sustituye a otro ({@link ConstructionType#getInsteadOf}) solo va, en un distrito natural, donde ese
     * otro ({@code original}; nulo si no sustituye a ninguno o ya no existe) no se puede construir.
     */
    public static String insteadProblem(ConstructionType original, Site site) {
        if (original == null || site.orbital() || placeProblem(original, site) != null) {
            return null;
        }
        return "En este distrito se construye en su lugar: " + original.getName() + ".";
    }

    /** Un extractor va en el yacimiento que saca o, si saca su recurso del entorno, donde no hay ninguno. */
    private static String depositProblem(ConstructionType t, Site site) {
        if (t.drawsAmbient()) {
            return site.sourceBuilding().isEmpty() ? null : ON_DEPOSIT;
        }
        return t.getProductionBuilding().equals(site.sourceBuilding()) ? null : NO_DEPOSIT;
    }

    private static String urbanizabilityProblem(Urbanizability needed, Urbanizability actual) {
        return "Necesita un distrito de urbanizabilidad " + needed.getLabel().toLowerCase(Locale.ROOT)
                + (needed == Urbanizability.HIGH ? "" : " o más") + " (este: " + actual.getLabel().toLowerCase(Locale.ROOT)
                + ").";
    }

    /**
     * Un edificio único por colonia ({@link ConstructionKind#onePerColony}) no se construye en una ranura libre si la
     * colonia ya tiene uno de su clase, construido o en obras ({@code present}); subirlo de nivel, sí.
     */
    public static String uniqueProblem(ConstructionType t, Occupant occupant, Set<ConstructionKind> present) {
        return t.getKind().onePerColony() && occupant == null && present.contains(t.getKind()) ? ONE_PER_COLONY
                : null;
    }

    /** Lo mismo con los únicos por distrito ({@link ConstructionKind#onePerDistrict}): {@code present}, los del distrito. */
    public static String uniqueInDistrictProblem(ConstructionType t, Occupant occupant, Set<ConstructionKind> present) {
        return t.getKind().onePerDistrict() && occupant == null && present.contains(t.getKind()) ? ONE_PER_DISTRICT
                : null;
    }

    /** Nivel en el que queda un edificio tras demoler uno (0 = desaparece). */
    public static int demolishedLevel(int level) {
        return Math.max(0, level - 1);
    }

    /** Clases de construcción de esos códigos (lo construido y lo encargado en una colonia o un distrito); ignora los que no existen. */
    public static Set<ConstructionKind> kindsOf(Collection<String> typeCodes, Map<String, ConstructionType> byCode) {
        Set<ConstructionKind> out = EnumSet.noneOf(ConstructionKind.class);
        for (String code : typeCodes) {
            ConstructionType t = byCode.get(code);
            if (t != null) {
                out.add(t.getKind());
            }
        }
        return out;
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

    /** Nivel máximo que permite el centro de gobierno (una colonia sin él puede construir a nivel 1). */
    public static int levelCap(int governmentLevel) {
        return Math.max(1, governmentLevel);
    }

    /** El centro de gobierno local limita el nivel de los demás edificios de su colonia; {@code null} si cabe. */
    public static String governmentProblem(ConstructionType t, int targetLevel, int governmentLevel) {
        if (t.getKind() == ConstructionKind.LOCAL_GOVERNMENT || targetLevel <= levelCap(governmentLevel)) {
            return null;
        }
        return "El centro de gobierno local limita los edificios a nivel " + levelCap(governmentLevel)
                + ": súbelo antes.";
    }
}