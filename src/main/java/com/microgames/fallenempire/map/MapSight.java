package com.microgames.fallenempire.map;

import java.util.Set;

/**
 * Qué sistemas ve un jugador: en ellos se ven los planetas, los distritos, las bases y las naves (docs/plan-colonias.md
 * 6.14). Lo usa la pantalla del mapa; lo implementa el paquete vision (que conoce colonias, bases y flotas, de niveles
 * por encima del mapa). El personal lo ve todo: eso lo decide quien llama.
 */
public interface MapSight {

    Set<Long> visibleSystems(long gameId, long userId);
}