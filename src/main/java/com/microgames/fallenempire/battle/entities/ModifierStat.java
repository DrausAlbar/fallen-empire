package com.microgames.fallenempire.battle.entities;

public enum ModifierStat {
    DAMAGE,
    PENETRATION,
    ACCURACY,
    EVASION,
    SIGNATURE,   // furtividad = bajar la firma
    SPEED,
    SENSORS,     // frecuencia de onda de los sensores de ESTE grupo (velocidad a la que gana inteligencia)
    ACQUISITION, // rapidez con la que ESTE grupo fija objetivos
    SHIELD_REGEN,
    INTERCEPTION,
    TRACKABILITY, // facilidad de fijación: rapidez con la que el ENEMIGO rastrea a ESTE grupo (multiplica su adquisición contra él; antes EXPOSURE)
    TRACKING,    // velocidad de seguimiento de las armas de ESTE grupo (frente a la evasión del blanco)
    INFO_LOSS,   // rapidez con la que el ENEMIGO pierde inteligencia sobre ESTE grupo cuando baja hacia su objetivo
    REVEAL,      // cuánto delata cada disparo de ESTE grupo (multiplica la ganancia de información del enemigo y, si
                 // es mayor que 1, también el tope)
    REACH,       // distancia máxima a la que disparan las armas de ESTE grupo (×0: solo a su propia zona); no afecta a
                 // la fijación de blancos
    SENSOR_RANGE,    // tolerancia del foco de potencia de los sensores de ESTE grupo (más ancho: ve bien a más distancias)
    NEIGHBOR_RANGE,  // sin uso desde la puntería nueva (0.0.2d): el fuego de apoyo usa TRACKING; se conserva por las filas guardadas
    CANNON_REVEAL,   // delación de los cañones (no misiles) de ESTE grupo; se suma a REVEAL como multiplicador
    NEAREST_TARGET,  // > 1: las armas de ESTE grupo solo eligen entre los blancos más cercanos que pueden atacar
    SENSORS_SAME_ZONE, // frecuencia de los sensores de ESTE grupo frente a los enemigos de su propia zona
    SENSORS_NEXT_ZONE, // ... a 1 zona
    SENSORS_FAR_ZONE,  // ... a 2 zonas (más lejos, sin cambio)
    FOCUS_FIRE,        // multiplica la fracción de las naves de ESTE grupo que hacen fuego focalizado (máximo todas)
    SERVICE_CADENCE,   // multiplica la cadencia de las bahías de servicio de ESTE grupo (< 1: repara más veces por turno)
    CADENCE,           // multiplica la cadencia de las armas de ESTE grupo (turnos entre disparos: < 1, más rápido)
    INTEL_TARGET       // puntos que suma ESTE grupo al objetivo de inteligencia de lo que observa (reconocimiento; se suma)
}
