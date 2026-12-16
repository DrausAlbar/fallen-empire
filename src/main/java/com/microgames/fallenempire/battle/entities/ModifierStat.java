package com.microgames.fallenempire.battle.entities;

public enum ModifierStat {
    DAMAGE,
    PENETRATION,
    ACCURACY,
    EVASION,
    SIGNATURE,   // furtividad = bajar la firma
    SPEED,
    SENSORS,
    ACQUISITION, // rapidez con la que ESTE grupo fija objetivos
    SHIELD_REGEN,
    INTERCEPTION,
    EXPOSURE,    // rapidez con la que el ENEMIGO fija a ESTE grupo como objetivo (multiplica su adquisición contra él)
    TRACKING,    // velocidad de seguimiento de las armas de ESTE grupo (frente a la evasión del blanco)
    INFO_LOSS,   // rapidez con la que el ENEMIGO pierde información sobre ESTE grupo cuando baja hacia su tope
    REVEAL,      // cuánto delata cada disparo de ESTE grupo (multiplica la ganancia de información del enemigo y, si
                 // es mayor que 1, también el tope)
    REACH,       // distancia máxima a la que disparan las armas de ESTE grupo (×0: solo a su propia zona); no afecta a
                 // la fijación de blancos
    CLOSE_DETECTION, // rapidez con la que ESTE grupo gana información de los enemigos de su propia zona
    NEIGHBOR_RANGE,  // eficacia a 1 zona de los cañones (no misiles) de ESTE grupo, sin pasar de su eficacia en la misma zona
    CANNON_REVEAL,   // delación de los cañones (no misiles) de ESTE grupo; se suma a REVEAL como multiplicador
    NEAREST_TARGET,  // > 1: las armas de ESTE grupo solo eligen entre los blancos más cercanos que pueden atacar
    SENSORS_SAME_ZONE, // potencia de los sensores de ESTE grupo frente a los enemigos de su propia zona
    SENSORS_NEXT_ZONE, // ... a 1 zona
    SENSORS_FAR_ZONE   // ... a 2 zonas (más lejos, sin cambio)
}
