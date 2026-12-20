package com.microgames.fallenempire.game.dto;

import java.time.LocalDateTime;

import com.microgames.fallenempire.game.entities.GameStatus;

/**
 * Partida en la que juega el usuario, para la sección "Tus partidas" del inicio. {@code battle} es null si ahora no
 * tiene ninguna batalla en curso en ella. En Thymeleaf se accede con g.name(), g.battle(), etc.
 */
public record MyGame(
        Long id,
        String name,
        String typeName,
        GameStatus status,
        long players,
        int maxPlayers,
        LocalDateTime startsAt,
        ActiveBattle battle) {

    /**
     * Batalla en curso del usuario. waitingStart: está en la pantalla previa (algún bando no ha pulsado "Empezar");
     * youReady: el usuario ya lo ha pulsado.
     */
    public record ActiveBattle(String name, boolean waitingStart, boolean youReady) {

        /** Le toca a él pulsar "Empezar": se resalta en el inicio. */
        public boolean waitingForYou() {
            return waitingStart && !youReady;
        }
    }

    public boolean hasActiveBattle() {
        return battle != null;
    }
}
