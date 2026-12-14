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
    EXPOSURE     // rapidez con la que el ENEMIGO fija a ESTE grupo como objetivo (multiplica su adquisición contra él)
}
