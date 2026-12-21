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
    TARGET_INVALID("El grupo a reforzar debe ser de la misma clase y zona, estar en posición y sin otra orden en curso."),
    RETREAT_ZONE_INVALID("La zona de repliegue debe estar en la retaguardia del grupo."),
    RECEIVING_REINFORCEMENT("Este grupo va a recibir refuerzos: solo puede mantener posición."),
    NOT_SELECTABLE("Esa orden no está disponible."),
    NOTHING_TO_CANCEL("El grupo no tiene ninguna misión que cancelar."),
    EXPOSED("El enemigo ve este grupo: la misión solo sale con la exposición en «Furtivo»."),
    LOW_FUEL("No le queda combustible suficiente para la misión."),
    BEYOND_CONTACT("La zona objetivo queda más allá del primer contacto enemigo."),
    BOMBING_TARGET_INVALID("Elige un grupo enemigo con al menos «Analizando» de inteligencia como objetivo."),
    TORPEDO_DRY("No le queda munición de torpedo para el bombardeo.");

    private final String message;

    OrderRejection(String message) {
        this.message = message;
    }

    public String getMessage() {
        return message;
    }
}
