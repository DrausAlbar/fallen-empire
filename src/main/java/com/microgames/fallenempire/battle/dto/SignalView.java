package com.microgames.fallenempire.battle.dto;

/**
 * Una fuente de señal de un contacto: el canal, la señal bruta ("×1,84" o "—"), si se capta y si es la que da el
 * objetivo más alto (lead).
 */
public record SignalView(String label, String value, boolean heard, boolean lead) {
}
