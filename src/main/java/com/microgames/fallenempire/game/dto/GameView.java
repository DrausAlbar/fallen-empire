package com.microgames.fallenempire.game.dto;

import java.time.LocalDateTime;

import com.microgames.fallenempire.game.entities.GameStatus;

/** Datos de la pantalla de una partida. Se calcula en el servidor para no exponer entidades. */
public record GameView(
        Long id,
        String name,
        GameStatus status,
        double speedFactor,
        long gameSeconds,
        LocalDateTime startsAt) {
}