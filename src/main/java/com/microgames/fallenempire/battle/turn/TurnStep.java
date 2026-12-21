package com.microgames.fallenempire.battle.turn;

/**
 * Una etapa del turno de batalla: lee del TurnContext lo que dejaron las anteriores y deja lo suyo. Las etapas van en
 * un orden fijo (BattleTurnService): estrategias → tácticas y velocidad → órdenes → ejecución → combate → guardado →
 * secuelas de las misiones → reloj → informe. Cambiar el orden cambia el resultado (azar compartido, lecturas de la BD).
 */
public interface TurnStep {

    void run(TurnContext ctx);
}
