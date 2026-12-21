package com.microgames.fallenempire.battle.report;

import java.util.List;

import com.microgames.fallenempire.battle.entities.SideRole;

/**
 * Lo que el informe necesita de un grupo al terminar un UT (se toma antes de borrar los destruidos).
 *
 * @param name         nombre para su propio bando ("CR-1")
 * @param callsign     indicativo con el que lo ve el enemigo ("K07")
 * @param shipsBefore  naves antes del combate del UT
 * @param shipsAfter   naves al terminar (0 si cayó)
 * @param seenByEnemy  inteligencia que tiene de él el bando contrario al terminar el combate
 * @param mission      nombre de la misión que llevaba al empezar el UT (null si ninguna)
 * @param shipValue    valor de una nave de su clase (ShipValue)
 * @param hullFraction casco que le queda respecto al máximo de sus naves (0..1)
 * @param fuel         combustible (% por nave)
 * @param reserveEmpty armas (código) con munición en el cargador pero la reserva vacía
 * @param dry          armas (código) sin cargador ni reserva: ya no disparan
 */
public record ReportStack(Long id, SideRole role, String className, String name, String callsign,
                          int shipsBefore, int shipsAfter, double seenByEnemy, String mission, double shipValue,
                          double hullFraction, double fuel, List<String> reserveEmpty, List<String> dry) {

    public ReportStack {
        reserveEmpty = reserveEmpty == null ? List.of() : List.copyOf(reserveEmpty);
        dry = dry == null ? List.of() : List.copyOf(dry);
    }

    public int shipsLost() {
        return Math.max(0, shipsBefore - shipsAfter);
    }

    public boolean destroyed() {
        return shipsBefore > 0 && shipsAfter <= 0;
    }
}
