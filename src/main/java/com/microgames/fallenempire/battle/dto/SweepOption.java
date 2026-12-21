package com.microgames.fallenempire.battle.dto;

/**
 * Un botón del barrido del radar (SensorSweep) con lo que da en este grupo: velocidad de escaneo con señal 1 (% del
 * camino al objetivo por UT) y cono (firma que necesita a distancia 0, con la potencia de serie).
 */
public record SweepOption(String code, String label, String description, int speedPercent, int cone) {
}
