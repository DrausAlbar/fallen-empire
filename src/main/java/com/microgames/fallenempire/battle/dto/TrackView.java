package com.microgames.fallenempire.battle.dto;

/**
 * Una pista: su nombre (Principal, Prioritaria, Oportunidad), el blanco (null si está libre) y su clase o tamaño,
 * la barra (0-100 %), los ticks que faltan para el umbral más bajo y si el blanco lo fijó el jugador.
 */
public record TrackView(String channel, String target, String targetClass, int percent, String eta,
                        boolean requested) {
}
