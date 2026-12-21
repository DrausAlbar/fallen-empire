package com.microgames.fallenempire.battle.entities;

/**
 * Comportamiento de una orden. Solo las órdenes con lógica propia tienen un valor distinto de STANDARD;
 * el resto se describe únicamente con los datos del catálogo (duración, desplazamiento, modificadores...).
 */
public enum OrderBehavior {
    STANDARD,    // se rige por los datos del catálogo
    HOLD,        // mantener posición: sin restricciones ni CD, último recurso cuando una orden no es válida
    FALL_BACK,   // repliegue controlado de un grupo en posición a una zona de su retaguardia (BattleOrder.targetZone):
                 // al 75 % de velocidad y combatiendo con normalidad
    WITHDRAW,    // retirada: cancela la misión (en la ida o en destino) y vuelve a la zona anterior a su origen,
                 // sin disparar y con las defensas del viaje
    REINFORCE,   // suma este grupo a otro de su bando, clase y zona (BattleOrder.targetStack)
    RECONNAISSANCE,  // misión de reconocimiento (caza ligero): reglas, controles y estados en missions.reconnaissance.Reconnaissance
    BOMBING          // misión de bombardeo (caza pesado): por ahora solo el sitio en el menú, desactivada (COMING_SOON)
}
