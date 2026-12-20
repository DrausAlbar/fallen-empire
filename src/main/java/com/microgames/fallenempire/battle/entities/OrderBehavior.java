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
    STRIKE,      // incursión: va a la zona de un grupo enemigo localizado (BattleOrder.targetStack) y lo ataca
    EFFECT,      // sin movimiento: aplica los modificadores de la orden durante durationTurns, al grupo o, si la orden
                 // es sideWide, a todos los grupos del bando (órdenes de la nave capital); el grupo sigue en posición
    BARRAGE,     // artillería: deja de disparar hasta que sus dos armas estén listas y entonces dispara todas a la vez
                 // (BattleStack.barrageTurn); mientras espera solo admite la retirada
    ENERGY_TRANSFER, // transfiere escudo a un grupo aliado de su zona (BattleOrder.targetStack)
    RECONNAISSANCE   // misión de reconocimiento (caza ligero): reglas, controles y estados en maneuvers.Reconnaissance
}
