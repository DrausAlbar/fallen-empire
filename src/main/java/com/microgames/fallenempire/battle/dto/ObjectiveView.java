package com.microgames.fallenempire.battle.dto;

/**
 * Objetivo y moral. zone: índice de la zona en el eje; holder: quién la controla ("OWN", "ENEMY" o null);
 * capturing: quién la está tomando (mismos valores) y ticksToCapture, las UT que le faltan (null si nadie);
 * captureTicks y moraleLoss: las reglas de la batalla (de su tipo de partida), para la ayuda.
 */
public record ObjectiveView(String zoneName, int zone, String holder, String capturing, Integer ticksToCapture,
                            int ownMorale, int enemyMorale, int captureTicks, int moraleLoss) {
    public boolean ownHolds() { return "OWN".equals(holder); }
    public boolean enemyHolds() { return "ENEMY".equals(holder); }
}
