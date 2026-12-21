package com.microgames.fallenempire.battle.entities;

public enum ModifierStat {
    DAMAGE,
    PENETRATION,
    ACCURACY,
    EVASION,
    SIGNATURE,   // firma física (tamaño) de ESTE grupo: la que ve el radar
    THERMAL_EMISSION,    // emisión térmica de ESTE grupo (la que oye el pasivo enemigo)
    ELECTRONIC_EMISSION, // emisión electrónica de ESTE grupo (su radar encendido)
    SPEED,
    SENSORS,     // velocidad de escaneo del radar de ESTE grupo
    ACQUISITION, // rapidez con la que ESTE grupo fija objetivos
    SHIELD_REGEN,
    TRACKABILITY, // facilidad de fijación: rapidez con la que el ENEMIGO rastrea a ESTE grupo (multiplica su adquisición contra él; antes EXPOSURE)
    TRACKING,    // velocidad de seguimiento de las armas de ESTE grupo (frente a la evasión del blanco)
    INFO_LOSS,   // rapidez con la que el ENEMIGO pierde inteligencia sobre ESTE grupo cuando baja hacia su objetivo
    REVEAL,      // cuánto emite cada disparo de ESTE grupo (multiplica la emisión de sus andanadas: el pulso)
    REACH,       // distancia máxima a la que disparan las armas de ESTE grupo (×0: solo a su propia zona); no afecta a
                 // la fijación de blancos
    SENSOR_RANGE,    // tolerancia del foco de los sensores de ESTE grupo (más ancho: ve bien a más distancias)
    FOCUS_FIRE,        // multiplica la fracción de las naves de ESTE grupo que hacen fuego focalizado (máximo todas)
    INTEL_TARGET       // puntos que suma ESTE grupo al objetivo de inteligencia de lo que observa (reconocimiento; se suma)
}
