package com.microgames.fallenempire.colony.rules;

/**
 * Forma de una colonia (docs/plan-colonias.md 2.3): sus distritos naturales, por su posición (1..n), y el distrito
 * orbital, la base del planeta, en la posición 0. Cada distrito tiene sus ranuras de edificio. Borrador: 3 ranuras por
 * distrito natural y 4 en el orbital.
 */
public final class ColonyLayout {

    public static final int ORBITAL_POSITION = 0;
    public static final int DISTRICT_SLOTS = 3;
    public static final int ORBITAL_SLOTS = 4;
    /** Obras en cola como mucho por colonia (la primera, en marcha). */
    public static final int MAX_QUEUE = 5;
    /** Energía que genera el distrito orbital de toda colonia (con el factor solar), para empezar sin plantas. */
    public static final int ORBITAL_ENERGY = 6;

    private ColonyLayout() {
    }

    public static int slots(int position) {
        return position == ORBITAL_POSITION ? ORBITAL_SLOTS : DISTRICT_SLOTS;
    }

    public static boolean validSlot(int position, int slot) {
        return position >= 0 && slot >= 1 && slot <= slots(position);
    }
}