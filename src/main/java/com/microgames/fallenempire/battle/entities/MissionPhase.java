package com.microgames.fallenempire.battle.entities;

/** Fase de la misión que ejecuta un grupo. NONE = sin misión (el grupo está libre). */
public enum MissionPhase {
    NONE,
    OUTBOUND,    // viajando hacia el destino
    ON_STATION,  // en el destino, cumpliendo la duración de la orden
    RETURNING    // volviendo a la zona de origen
}
