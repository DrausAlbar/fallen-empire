package com.microgames.fallenempire.economy.catalog;

import java.util.Arrays;
import java.util.List;

/**
 * Tipo de almacén que pide un recurso (docs/almacenes.md). Lo lleva la ficha del recurso ({@link Resource#getStorageType});
 * si no se ha elegido ninguno, es el de {@link #automatic}. El orden es el de la página de almacenes.
 */
public enum StorageType {
    /** El agua del almacén va ahora con los líquidos: solo queda para las fichas guardadas con él. */
    WATER("Agua"),
    ENERGY("Energía"),
    AGRICULTURAL("Agrícola"),
    GAS("Gas"),
    MATERIAL("Materiales"),
    LIQUID("Líquidos"),
    INDUSTRIAL("Industrial"),
    COMPONENT("Componentes"),
    GOODS("Mercancías"),
    MILITARY("Militar");

    private final String label;

    StorageType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** Agua y energía: no se reparten; su espacio es una reserva de infraestructura (colony.catalog.ReserveKind). */
    public boolean isInfrastructure() {
        return this == WATER || this == ENERGY;
    }

    /** Los que se pueden elegir en la ficha de un recurso. */
    public static List<StorageType> choices() {
        return Arrays.stream(values()).filter(t -> t != WATER).toList();
    }

    /** El que le toca a un recurso por su grupo, si su ficha no dice otro. */
    public static StorageType automatic(ResourceGroup group) {
        return switch (group) {
            case INFRASTRUCTURE -> LIQUID;
            case RAW_MATERIAL -> MATERIAL;
            case REFINED -> INDUSTRIAL;
            case COMPONENT -> COMPONENT;
            case MANUFACTURED, PROGRESS -> GOODS;
        };
    }
}
