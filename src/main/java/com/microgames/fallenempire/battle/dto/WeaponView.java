package com.microgames.fallenempire.battle.dto;

import java.util.List;

/**
 * Arma de una ranura del grupo propio: tipo, armas por nave, recarga y turnos que faltan para disparar.
 * state: Recargando, Disparando, Fijado, Apuntando o Sin blanco; stateKind: su color (reload, fire, locked, aim o
 * idle); target: nombre del blanco (null si no tiene); ammo: munición (marcador hasta que existan los suministros).
 */
public record WeaponView(int slot, String name, int mounts, int cooldownTurns, int turnsToReady,
                         String state, String stateKind, String target, String ammo,
                         int damage, int penetration, boolean missile,
                         List<RangeCell> ranges,     // esquive por distancia (unidades, cada 400) contra un blanco de agilidad 1; vacío si no se muestra
                         List<Fact> facts,           // ficha completa del arma; vacía en los enemigos
                         boolean service,            // bahía de servicio: repara, no dispara
                         int ammoPercent,            // munición que le queda (cargador y reserva) en %; -1 si no se muestra
                         int aimPercent,             // fijación sobre su mejor blanco respecto a su umbral, en %; -1 si no apunta
                         List<ChannelView> channels, // pistas de la computadora del grupo y su fijación propia (vacío en enemigos y bahías)
                         List<TargetChoice> choices) {   // blancos que puede seguir, para fijar uno como prioritario (vacío si no se muestra)
}
