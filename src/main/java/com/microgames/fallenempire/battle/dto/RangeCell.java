package com.microgames.fallenempire.battle.dto;

/** Eficacia de un arma a una distancia (0 = misma zona); percent -1 si no llega. */
public record RangeCell(int distance, int percent) {
}
