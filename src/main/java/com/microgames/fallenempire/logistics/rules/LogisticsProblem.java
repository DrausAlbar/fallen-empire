package com.microgames.fallenempire.logistics.rules;

/** Estado de una orden logística en el último pulso: lo que la pantalla enseña como motivo (paso 6.3). */
public enum LogisticsProblem {
    OK("Cumpliendo", false),
    DONE("Cupo del ciclo cumplido", false),
    TRAVELLING("En viaje", false),
    ENGAGED("La flota está trabada en combate", true),
    BLOCKADED("La colonia de origen o de destino está bloqueada", true),
    PAUSED("En pausa", false),
    NO_CARGO_SHIPS("Faltan cargueros: la flota no lleva naves de carga", true),
    NO_GOODS("Falta mercancía en el origen (o solo queda el mínimo que dejar)", true),
    DESTINATION_FULL("El almacén de destino está lleno", true),
    NO_ROUTE("No hay ruta entre origen y destino", true),
    NO_FLEET("La flota asignada ya no existe", true),
    COLONY_LOST("El origen o el destino ya no es una colonia tuya", true);

    private final String label;
    private final boolean failing;

    LogisticsProblem(String label, boolean failing) {
        this.label = label;
        this.failing = failing;
    }

    public String getLabel() {
        return label;
    }

    /** Si impide cumplir la orden. */
    public boolean isFailing() {
        return failing;
    }
}