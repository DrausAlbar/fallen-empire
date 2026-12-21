package com.microgames.fallenempire.battle.dto;

import java.util.List;

/**
 * Computadora de tiro del grupo en la tarjeta grande (TrackingFormulas): nombre de la pieza montada, número de
 * pistas, adquisición (lo que gana cada barra por tick), retención (% de la barra que conserva una pista cuyo
 * blanco se pierde), las pistas y el umbral de cada arma (marcas en las barras: dispara desde ahí).
 */
public record FireControlPanel(String name, int channels, String acquisition, int retentionPercent,
                               List<TrackView> tracks, List<WeaponMark> marks) {

    /** Estado de una pista: free (sin blanco), ready (alguna arma ya puede disparar) o tracking (rastreando). */
    public String state(TrackView t) {
        if (t.target() == null) {
            return "free";
        }
        return marks.stream().anyMatch(m -> t.percent() >= m.percent()) ? "ready" : "tracking";
    }
}
