package com.microgames.fallenempire.fleet.view;

import java.util.List;

/** Lo que enseña la pantalla de flotas (docs/plan-colonias.md 5.3 y 5.4). */
public final class FleetViews {

    private FleetViews() {
    }

    /** Cabecera: los mismos campos que la del imperio, para la cabecera común (fragments/colony_fr.html). */
    public record Head(long gameId, String gameName, String date, long credits, boolean running) {
    }

    public record FleetsPage(Head head, List<FleetRow> fleets, List<Option> destinations, List<Option> stances) {
    }

    /**
     * Una flota: dónde está o hacia dónde va, cuándo llega al siguiente sistema, su destino final y los saltos que
     * le faltan, postura, velocidad, naves, las flotas con las que se puede unir, si está trabada en combate y adónde se
     * retirará (paso 7.3).
     */
    public record FleetRow(long id, String name, String where, boolean moving, String nextArrival, String destination,
                           int jumpsLeft, String stance, String stanceLabel, int speed, List<ShipLine> ships,
                           List<Option> mergeWith, boolean busy, int cargoCapacity, String cargo, boolean engaged,
                           String retreatTo, String stanceDescription, List<Option> colonizeTargets) {
    }

    public record ShipLine(String classCode, String className, int count) {
    }

    public record Option(String value, String label) {
    }
}