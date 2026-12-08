package com.microgames.fallenempire.game.entities;

public enum GameStatus {
    LOBBY,      // creada, aún no empezó: se puede entrar, el reloj está parado
    RUNNING,    // en curso: el reloj avanza
    FINISHED    // terminada: el reloj queda congelado
}
