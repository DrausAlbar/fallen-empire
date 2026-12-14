package com.microgames.fallenempire.battle.entities;

/**
 * Comportamiento de una orden. Solo las órdenes con lógica propia tienen un valor distinto de STANDARD;
 * el resto se describe únicamente con los datos del catálogo (duración, desplazamiento, modificadores...).
 */
public enum OrderBehavior {
    STANDARD,    // se rige por los datos del catálogo
    HOLD,        // mantener posición: sin restricciones ni CD, último recurso cuando una orden no es válida
    FALL_BACK,   // repliegue a una zona de la retaguardia (BattleOrder.targetZone); cancela la misión en la ida o en destino
    REINFORCE,   // suma este grupo a otro de su bando, clase y zona (BattleOrder.targetStack)
    STRIKE       // incursión: va a la zona de un grupo enemigo localizado (BattleOrder.targetStack) y lo ataca
}
