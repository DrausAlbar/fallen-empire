package com.microgames.fallenempire.battle.dto;

import java.util.List;

/** Zonas ordenadas desde tu reserva hasta la reserva enemiga. */
/** ownGroups y enemyGroups: las mismas tarjetas, agrupadas por clase (o tamaño) y ordenadas para el mapa. */
public record ZoneView(String name, List<UnitCard> own, List<UnitCard> enemy,
                       List<CardGroup> ownGroups, List<CardGroup> enemyGroups,
                       ZoneRuler ruler) {             // regla de distancias de la zona (ZoneRulers); null si no hay
    public ZoneView(String name, List<UnitCard> own, List<UnitCard> enemy,
                    List<CardGroup> ownGroups, List<CardGroup> enemyGroups) {
        this(name, own, enemy, ownGroups, enemyGroups, null);
    }
}
