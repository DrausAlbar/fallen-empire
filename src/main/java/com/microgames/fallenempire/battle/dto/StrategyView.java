package com.microgames.fallenempire.battle.dto;

import java.util.List;

/**
 * Estrategia de un bando: la actual (null antes del primer turno) y hasta qué turno dura, la elegida para el
 * próximo ciclo (null = sigue la actual) y las que se pueden elegir.
 */
public record StrategyView(String currentName, String currentDescription, int endsAtTurn, Long pendingId,
                           String pendingName, List<StrategyOption> options, boolean canChoose) {
}
