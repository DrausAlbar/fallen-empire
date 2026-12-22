package com.microgames.fallenempire.warfare.rules;

/**
 * Defensas planetarias y orbitales en combate (docs/plan-colonias.md 7.4): cada nivel de una construcción de defensa
 * pone unidades de su clase estática en los combates de su sistema, del lado del dueño de la colonia. No se retiran ni
 * interceptan. Las unidades destruidas se reparan fuera de combate, REPAIR_UNITS_PER_PULSE por pulso y edificio; el
 * edificio no pierde niveles. Puras.
 */
public final class DefenseRules {

    /** Unidades destruidas que se reparan en cada pulso sin combate en el sistema, por edificio. */
    public static final int REPAIR_UNITS_PER_PULSE = 1;

    private DefenseRules() {
    }

    /** Unidades en servicio: nivel × unidades por nivel, menos las destruidas. */
    public static int units(int level, int unitsPerLevel, int lost) {
        return Math.max(0, level * Math.max(0, unitsPerLevel) - Math.max(0, lost));
    }

    /** Destruidas que quedan tras un pulso de reparación. */
    public static int afterRepair(int lost) {
        return Math.max(0, lost - REPAIR_UNITS_PER_PULSE);
    }
}
