package com.microgames.fallenempire.battle.entities;

/** Fase de la misión que ejecuta un grupo. NONE = sin misión (el grupo está libre). */
public enum MissionPhase {
    NONE,
    OUTBOUND,    // viajando hacia el destino
    ON_STATION,  // en el destino, cumpliendo la duración de la orden
    RETURNING,   // volviendo a la zona de origen (misión cumplida) o retirándose (sin orden: retirada)
    /**
     * Misión cancelada, estado común a todas las misiones: vuelve a su zona de origen a la marcha
     * MissionLifecycle.CANCELLED_THROTTLE, con todo bloqueado (solo las bengalas defienden). Si le disparan, fracasa y se
     * retira. Al llegar empieza el enfriamiento de la orden.
     */
    CANCELLED
}
