package com.microgames.fallenempire.game.dto;

import java.time.LocalDateTime;

import com.microgames.fallenempire.game.entities.GameStatus;

/** Fila de la lista de partidas. En Thymeleaf se accede con game.name(), game.id(), etc. */
public record GameSummary(
        Long id,
        String name,
        String typeName,
        GameStatus status,
        long players,
        int maxPlayers,
        double speedFactor,
        LocalDateTime startsAt,
        boolean joined,
        boolean canJoin,
        boolean canSpectate) {       // personal que no juega en ella: puede verla como espectador
}
