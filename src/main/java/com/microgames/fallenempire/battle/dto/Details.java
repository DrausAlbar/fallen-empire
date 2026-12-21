package com.microgames.fallenempire.battle.dto;

import java.util.List;

/**
 * Datos ampliados de un grupo propio: casco y escudo en números (actual y máximo del grupo), regeneración del
 * escudo, blindaje, agilidad, firma, velocidad y sus sensores (tipo, descripción y potencia).
 */
public record Details(long hull, long hullMax, long shield, long shieldMax, long shieldRegen,
                      int armor, String agility, int signature, int speed,
                      String size, String acquisition, int missileDefense, int shieldHardness,
                      int sensorCeiling,                 // techo de su frecuencia: hasta qué inteligencia llega
                      int sensorCone,                    // cono del radar: firma de grupo que necesita a distancia 0
                      String sensorFrequency,            // frecuencia y velocidad de escaneo (% por UT, Amplio)
                      int sensorEmission,                // emisión: % que sube su propia firma
                      List<SensorRange> sensorRanges,    // objetivo de inteligencia por distancia y tamaño
                      int fuelPercent,                   // combustible de los postquemadores, en %
                      String fuelTankCost,               // suministros que cuesta llenar el depósito del grupo
                      boolean emergencyAvailable,        // su propulsión permite las maniobras de emergencia
                      boolean emergencyOn) {             // las tiene encendidas
}
