package com.microgames.fallenempire.battle.dto;

/** Marcha que se puede elegir al dar la orden: value 50, 75, 100 o -1 (postquemadores). */
public record SpeedOption(int value, String label, boolean preferred) {
}
