package com.microgames.fallenempire.battle.maneuvers;

import java.util.List;

import com.microgames.fallenempire.battle.entities.BattleZone;

/** Distancias entre zonas del eje 0-8, a partir de travelUnitsFromPrevious. Pura, sin BD. */
public final class ZoneGeometry {

    private final int[] position;

    /** @param zonesByAxis zonas ordenadas por axisIndex (BattleZoneRepository.findAllByOrderByAxisIndex) */
    public ZoneGeometry(List<BattleZone> zonesByAxis) {
        this(unitsOf(zonesByAxis));
    }

    private ZoneGeometry(int[] unitsFromPrevious) {
        position = new int[unitsFromPrevious.length];
        int acc = 0;
        for (int i = 0; i < unitsFromPrevious.length; i++) {
            if (i > 0) {
                acc += unitsFromPrevious[i];
            }
            position[i] = acc;
        }
    }

    /** Atajo para tests: unidades desde la zona anterior (el primer valor se ignora). */
    public static ZoneGeometry of(int... unitsFromPrevious) {
        return new ZoneGeometry(unitsFromPrevious);
    }

    private static int[] unitsOf(List<BattleZone> zones) {
        int[] units = new int[zones.size()];
        for (int i = 0; i < units.length; i++) {
            units[i] = zones.get(i).getTravelUnitsFromPrevious();
        }
        return units;
    }

    public int distance(int fromZone, int toZone) {
        return Math.abs(position[toZone] - position[fromZone]);
    }

    /** Turnos de viaje: 0 si es la misma zona; si no, redondeo hacia arriba y mínimo 1. */
    public int travelTurns(int fromZone, int toZone, int speed) {
        if (fromZone == toZone) {
            return 0;
        }
        if (speed <= 0) {
            throw new IllegalArgumentException("La velocidad debe ser positiva");
        }
        int units = distance(fromZone, toZone);
        return Math.max(1, (units + speed - 1) / speed);
    }
}
