package com.microgames.fallenempire.colony.rules;

/**
 * Forma de una colonia (docs/plan-colonias.md 2.3, docs/diseno-distritos.md): sus distritos naturales, por su posición
 * (1..n), y el distrito orbital, la base del planeta, en la posición 0. Los cupos de edificio de un distrito natural
 * vienen de su tamaño (mapa); el orbital tiene siempre {@code DistrictRules.ORBITAL_SLOTS}.
 */
public final class ColonyLayout {

    public static final int ORBITAL_POSITION = 0;
    /** Obras en cola como mucho por colonia (la primera, en marcha). */
    public static final int MAX_QUEUE = 5;

    private ColonyLayout() {
    }
}
