package com.microgames.fallenempire.battle.orders;

/** Motivo por el que una orden no se puede ejecutar. Se guarda en el informe del turno. */
public enum OrderRejection {
    STACK_BUSY("El grupo está en misión o en tránsito."),
    CLASS_NOT_ALLOWED("Esta clase de nave no puede recibir la orden."),
    ORIGIN_DEPTH("El grupo no está en una posición válida para la orden."),
    ON_COOLDOWN("La orden está en enfriamiento para este grupo."),
    PERCENT_INVALID("Porcentaje no permitido para esta orden."),
    GROUP_LIMIT("Se alcanzó el máximo de grupos del bando."),
    INVALID_DESTINATION("El destino queda fuera del campo de batalla."),
    TARGET_INVALID("El grupo a reforzar no es válido."),
    STRIKE_TARGET_INVALID("El objetivo debe ser un grupo enemigo con la posición fijada.");

    private final String message;

    OrderRejection(String message) {
        this.message = message;
    }

    public String getMessage() {
        return message;
    }
}
