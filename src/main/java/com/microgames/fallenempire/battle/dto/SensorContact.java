package com.microgames.fallenempire.battle.dto;

import java.util.List;

/**
 * Un enemigo que detectan los sensores del grupo: su código, la inteligencia (0-100), su nivel (IntelLevel) y su
 * tarjeta con lo que ese nivel deja ver (la del mapa; se abre al pulsar el contacto). id: el grupo enemigo (null en
 * las muestras); priority: es el blanco prioritario del grupo (se elige desde la tarjeta del contacto); gathering:
 * este grupo es quien recolecta su inteligencia (el mejor observador del bando: BattleVisibility.bestObserverId);
 * si no, la comparte de otro. signals: la señal bruta de cada canal en el último tick (SignalViews).
 */
public record SensorContact(Long id, String name, int intel, Exposure level, UnitCard card, boolean priority,
                            boolean gathering, List<SignalView> signals) {
}
