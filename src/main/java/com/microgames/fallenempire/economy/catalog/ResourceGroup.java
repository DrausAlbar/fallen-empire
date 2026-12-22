package com.microgames.fallenempire.economy.catalog;

/** Grupo de un recurso: en qué punto de la cadena está (columna "Grupo" del catálogo de economía). */
public enum ResourceGroup {
    INFRASTRUCTURE("Infraestructura"),
    RAW_MATERIAL("Materia prima"),
    REFINED("Material refinado"),
    COMPONENT("Componente industrial"),
    MANUFACTURED("Producto manufacturado"),
    PROGRESS("Progreso");

    private final String label;

    ResourceGroup(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
