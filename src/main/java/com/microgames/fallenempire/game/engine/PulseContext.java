package com.microgames.fallenempire.game.engine;

import java.util.Random;

import com.microgames.fallenempire.game.entities.Game;

/**
 * Lo que recibe cada etapa del pulso: la partida (bloqueada), el número del pulso (desde 1), su instante en segundos
 * de juego y el azar del pulso, el único que pueden usar sus etapas, compartido y en su orden.
 */
public record PulseContext(Game game, long pulse, long atGameSeconds, Random random) {
}