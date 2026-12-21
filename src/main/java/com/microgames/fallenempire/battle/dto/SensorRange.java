package com.microgames.fallenempire.battle.dto;

import java.util.List;

/** Objetivo de inteligencia que dan los sensores a una distancia de referencia, para blancos pequeño, mediano y grande. */
public record SensorRange(String distance, List<SensorCap> caps) {
}
