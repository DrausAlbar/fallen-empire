package com.microgames.fallenempire.map.view;

import java.util.Set;

import org.springframework.stereotype.Component;

/**
 * Qué sistemas ve un jugador: en ellos se ven los planetas, los distritos, las bases y las naves (docs/plan-colonias.md
 * 6.14). Hasta que haya colonias, bases y flotas (paso 2.4) un jugador no ve ninguno; el personal lo ve todo.
 */
@Component
public class MapSight {

    public Set<Long> visibleSystems(long gameId, long userId, boolean staff) {
        return Set.of();
    }
}