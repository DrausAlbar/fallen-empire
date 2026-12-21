package com.microgames.fallenempire.battle.maneuvers;

/** Hecho ocurrido al ejecutar órdenes; alimenta el informe del turno. */
public record ManeuverEvent(Type type, Long stackId, Long otherStackId) {

    public enum Type {
        SPLIT,              // stackId = padre, otherStackId = hijo
        REINFORCED,         // stackId = grupo absorbido (ya borrado), otherStackId = receptor
        MISSION_STARTED,
        MISSION_CANCELLED,  // repliegue de un grupo en misión
        RETREAT_STARTED,    // repliegue de un grupo en posición
        MISSION_FAILED,     // misión fracasada (reconocimiento atacado): se retira tras el combate
        MISSION_ABORTED,    // misión cancelada al detectarla (reconocimiento): vuelve a su origen
        ARRIVED,
        RETURN_STARTED,
        MISSION_ENDED,
        BOMBING_WAITING,    // bombardeo: espera a que el torpedo esté listo (la orden sigue dada)
        BOMBING_NO_TORPEDO, // bombardeo: sin munición de torpedo, la orden se anula
        BOMBING_DETECTED,   // bombardeo detectado en la ida: marcha 100, combate (salvo el torpedo)
        BOMBING_STRUCK,     // bombardeo: lanza el torpedo a su objetivo (misión cumplida)
        BOMBING_MISSED,     // bombardeo: no logra lanzar el torpedo a su objetivo (vuelve igual)
        BOMBING_CANCELLED   // bombardeo cancelado por el jugador: vuelve a su origen sin castigo
    }
}
