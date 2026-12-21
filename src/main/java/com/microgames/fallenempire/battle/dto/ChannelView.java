package com.microgames.fallenempire.battle.dto;

/** Una pista de la computadora de tiro (o la fijación propia del arma): a quién sigue, su barra (% del umbral del arma) y los ticks que le faltan. */
public record ChannelView(String channel, Long targetId, String target, String targetClass, int percent,
                          String eta) {
}
