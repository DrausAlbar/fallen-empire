package com.microgames.fallenempire.warfare.rules;

import java.util.ArrayList;
import java.util.List;

/**
 * Asedio por objetivos (docs/plan-colonias.md 7.5): una flota parada y armada declara su intención contra una colonia
 * hostil de su sistema; la protección de la partida decide si se permite. El bloqueo dura mientras las flotas que lo
 * declaran dominen la órbita: sin flotas armadas ni defensas en servicio del dueño de la colonia en el sistema.
 * Puras.
 */
public final class SiegeRules {

    public static final String NOT_STOPPED = "La flota tiene que estar parada en el sistema de la colonia.";
    public static final String NOT_ARMED = "Solo una flota armada puede asediar.";
    public static final String NOT_HOSTILE = "La colonia tiene que ser de otro imperio y estar en el sistema de la flota.";
    public static final String NOT_READY = "Ese objetivo de asedio aún no funciona.";
    public static final String NOT_ALLOWED = "La protección de la partida no permite ese objetivo contra esta colonia.";

    private SiegeRules() {
    }

    /** Errores al declarar un asedio; vacío = se puede. */
    public static List<String> declare(boolean stopped, boolean armed, boolean hostileColonyHere,
                                       SiegeObjective objective, ProtectionPolicy protection) {
        List<String> errors = new ArrayList<>();
        if (!stopped) {
            errors.add(NOT_STOPPED);
        }
        if (!armed) {
            errors.add(NOT_ARMED);
        }
        if (!hostileColonyHere) {
            errors.add(NOT_HOSTILE);
        }
        if (!objective.ready()) {
            errors.add(NOT_READY);
        } else if (!protection.allows(objective)) {
            errors.add(NOT_ALLOWED);
        }
        return errors;
    }

    /**
     * Si una colonia queda bloqueada: alguna flota armada y parada declara contra ella un objetivo que corta el
     * comercio, y su dueño no tiene en el sistema flotas armadas ni defensas en servicio.
     */
    public static boolean blockaded(boolean armedBesieger, boolean defenderArmed) {
        return armedBesieger && !defenderArmed;
    }
}