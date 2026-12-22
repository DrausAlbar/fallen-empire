package com.microgames.fallenempire.game.engine;

/** Clase de suceso del registro de un imperio. */
public enum LogKind {
    /** Informe de algo que ha pasado (fin de una construcción, llegada de una flota…). */
    REPORT("Informe"),
    /** Aviso que conviene mirar (almacén lleno, colonia bloqueada…). */
    NOTICE("Aviso"),
    /** Alerta urgente (ataque, asedio…). */
    ALERT("Alerta");

    private final String label;

    LogKind(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}