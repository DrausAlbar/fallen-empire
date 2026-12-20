package com.microgames.fallenempire.battle.entities;

public enum StackStatus {
    IN_POSITION,
    ON_MISSION,   // ejecutando una orden con movimiento
    IN_TRANSIT,   // viajando: no dispara, alta evasión, baja firma
    RETREATING   // sin uso (era la retirada por moral); se conserva por los datos antiguos
}
