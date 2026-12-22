package com.microgames.fallenempire.warfare.rules;

/**
 * Si dos jugadores se combaten (docs/plan-colonias.md P14b): lo decide la diplomacia de la partida (en guerra y no
 * aliados). {@link #ALL}, todos contra todos, es lo que había antes de la diplomacia y lo que usa la simulación de la
 * herramienta. Pura.
 */
@FunctionalInterface
public interface Hostility {

    Hostility ALL = (a, b) -> a != b;

    boolean hostile(long ownerA, long ownerB);
}