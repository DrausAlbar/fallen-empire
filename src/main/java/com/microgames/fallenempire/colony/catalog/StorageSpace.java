package com.microgames.fallenempire.colony.catalog;

import com.microgames.fallenempire.economy.catalog.StorageType;

/**
 * Para qué vale el espacio de almacén que da un edificio ({@link ConstructionType#getStorage}): para todo, repartido a
 * partes iguales entre todos los tipos (el centro de gobierno), solo para un tipo o una reserva de infraestructura.
 */
public enum StorageSpace {
    GENERAL("General (sirve para todo)", null, null),
    ALL_TYPES("Repartido entre todos los tipos", null, null),
    WATER(ReserveKind.WATER),
    ENERGY("Reserva de energía", null, null),
    FOOD(ReserveKind.FOOD),
    STRATEGIC(ReserveKind.STRATEGIC),
    AGRICULTURAL(StorageType.AGRICULTURAL),
    GAS(StorageType.GAS),
    MATERIAL(StorageType.MATERIAL),
    LIQUID(StorageType.LIQUID),
    INDUSTRIAL(StorageType.INDUSTRIAL),
    COMPONENT(StorageType.COMPONENT),
    GOODS(StorageType.GOODS),
    MILITARY(StorageType.MILITARY);

    private final String label;
    private final StorageType type;
    private final ReserveKind reserve;

    StorageSpace(StorageType type) {
        this(type.getLabel(), type, null);
    }

    StorageSpace(ReserveKind reserve) {
        this(reserve.getLabel(), null, reserve);
    }

    StorageSpace(String label, StorageType type, ReserveKind reserve) {
        this.label = label;
        this.type = type;
        this.reserve = reserve;
    }

    public String getLabel() {
        return label;
    }

    /** El tipo, o {@code null} si vale para varios o es una reserva. */
    public StorageType getType() {
        return type;
    }

    /** La reserva de mercancías que da, o {@code null}. */
    public ReserveKind getReserve() {
        return reserve;
    }

    /** Si es una reserva de infraestructura: no se reparte, se llena sola. */
    public boolean isInfrastructure() {
        return reserve != null || this == ENERGY;
    }
}
