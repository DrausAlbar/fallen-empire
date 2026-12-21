package com.microgames.fallenempire.battle.dto;

/**
 * Lo que el enemigo sabe de un grupo propio, por niveles: label ("Solo contacto", "Posición fijada",
 * "Identificado", "Número exacto", "Información completa") y kind para el color (contact, position, identified,
 * exact o full).
 */
/** Exposición de un grupo propio: lo que el enemigo sabe de él, por niveles (1 solo contacto … 5 información completa). */
public record Exposure(String label, String kind, int level, String icon) {
    public static final int MAX_LEVEL = 5;
}
