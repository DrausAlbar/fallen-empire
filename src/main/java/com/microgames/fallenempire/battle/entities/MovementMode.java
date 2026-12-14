package com.microgames.fallenempire.battle.entities;

/**
 * Cómo se comporta un grupo durante la ida de una misión con movimiento.
 * Las acciones automáticas durante el viaje dependen de este tipo.
 */
public enum MovementMode {
    TRANSIT,   // modo viaje: el grupo no dispara, esquiva más y se detecta menos
    ADVANCE    // avance: velocidad normal, el grupo sigue combatiendo (con los modificadores de la orden)
}
