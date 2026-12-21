package com.microgames.fallenempire.battle.dto;

/**
 * Un blanco que el arma puede seguir: indicativo, clase o tamaño, distancia, la pista que ya lo sigue (null si
 * ninguna), su barra respecto al umbral del arma y los ticks que tardaría como prioritario; requested: es el
 * blanco prioritario del grupo.
 */
public record TargetChoice(Long id, String name, String targetClass, String distance, String channel, int percent,
                           String eta, boolean requested) {
}
