package com.microgames.fallenempire.battle.maneuvers;

/** Hecho ocurrido al ejecutar órdenes; alimenta el informe del turno. */
public record ManeuverEvent(Type type, Long stackId, Long otherStackId) {

    public enum Type {
        SPLIT,              // stackId = padre, otherStackId = hijo
        REINFORCED,         // stackId = grupo absorbido (ya borrado), otherStackId = receptor
        MISSION_STARTED,
        MISSION_CANCELLED,  // repliegue de un grupo en misión
        RETREAT_STARTED,    // repliegue de un grupo en posición
        MISSION_FAILED,     // misión fracasada (encubierta detectada, reconocimiento atacado): se retira tras el combate
        MISSION_ABORTED,    // misión cancelada al detectarla (reconocimiento): vuelve a su origen
        ARRIVED,
        RETURN_STARTED,
        MISSION_ENDED,
        EFFECT_APPLIED      // orden sin movimiento (efecto, artillería, transferencia); otherStackId = destino, si lo hay
    }
}
