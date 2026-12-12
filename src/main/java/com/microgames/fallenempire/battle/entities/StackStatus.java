package com.microgames.fallenempire.battle.entities;

public enum StackStatus {
    IN_POSITION,
    ON_MISSION,   // ejecutando una orden con movimiento
    IN_TRANSIT,   // viajando: no dispara, alta evasión, baja firma
    RETREATING   // retirada por moral
}
