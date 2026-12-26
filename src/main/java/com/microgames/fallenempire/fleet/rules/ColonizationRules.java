package com.microgames.fallenempire.fleet.rules;

import java.util.ArrayList;
import java.util.List;

import com.microgames.fallenempire.colony.rules.PopulationRules;

/**
 * Colonización (docs/plan-colonias.md 9.1, P10): una flota parada con una nave colonia la gasta en un planeta libre de
 * su sistema; la colonia nace con su distrito orbital, que es la base de ese planeta, y sus colonos: todos si es
 * habitable, el mínimo si no. Las lunas no se colonizan así (colonia lunar, una obra de la colonia del planeta). Puras.
 */
public final class ColonizationRules {

    /** Código de la clase nave colonia en el catálogo de naves. */
    public static final String COLONY_SHIP = "COLONY_SHIP";
    /** Colonos que lleva una nave colonia a un planeta habitable. */
    public static final double SETTLERS = 1000;
    /** Metal que deja la nave colonia en el almacén de la colonia nueva, para sus primeros edificios. */
    public static final double START_METAL = 100;

    public static final String MOVING = "La flota tiene que estar parada en el sistema del planeta.";
    public static final String ENGAGED = "La flota está trabada en combate.";
    public static final String NO_SHIP = "La flota no lleva ninguna nave colonia.";
    public static final String NOT_HERE = "El planeta no está en el sistema de la flota.";
    public static final String MOON = "Las lunas se colonizan con una colonia lunar desde la colonia de su planeta.";
    public static final String TAKEN = "Ese planeta ya es una colonia.";
    public static final String RESERVED = "Ese planeta es el natal de un sector inicial.";
    public static final String NPC_ZONE = "No se puede colonizar en el núcleo imperial ni en las zonas de facción.";

    private ColonizationRules() {
    }

    /** Lo que impide colonizar; vacío = se puede. */
    public static List<String> problems(boolean moving, boolean engaged, boolean hasColonyShip, boolean inSystem,
                                        boolean moon, boolean colonized, boolean home, boolean npcZone) {
        List<String> out = new ArrayList<>();
        if (moving) {
            out.add(MOVING);
        }
        if (engaged) {
            out.add(ENGAGED);
        }
        if (!hasColonyShip) {
            out.add(NO_SHIP);
        }
        if (!inSystem) {
            out.add(NOT_HERE);
        } else if (moon) {
            out.add(MOON);
        } else if (colonized) {
            out.add(TAKEN);
        } else if (home) {
            out.add(RESERVED);
        } else if (npcZone) {
            out.add(NPC_ZONE);
        }
        return out;
    }

    /** Colonos de la colonia nueva; al menos, los que tiene toda colonia ({@link PopulationRules#founders}). */
    public static double settlers(boolean habitable) {
        return PopulationRules.founders(SETTLERS, habitable);
    }
}