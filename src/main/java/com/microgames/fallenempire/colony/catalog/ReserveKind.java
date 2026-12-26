package com.microgames.fallenempire.colony.catalog;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Las reservas de infraestructura que guardan mercancías (docs/almacenes.md): cada una, con su edificio y sus recursos, que
 * se reparten su espacio a partes iguales. Los edificios no las gastan, salvo los que lo indiquen
 * ({@link ConstructionType#isUsesReserves}). La de energía va aparte: no es una mercancía.
 */
public enum ReserveKind {
    /** Agua para la población. */
    WATER("Reserva de agua", true, "RES000"),
    /** Alimentos procesados para la población. */
    FOOD("Reserva de alimentos", true, "RES027"),
    /** Combustible y combustible espacial: nadie los gasta todavía. */
    STRATEGIC("Reserva estratégica", false, "RES042", "RES055");

    private final String label;
    private final boolean forPeople;
    private final List<String> codes;

    ReserveKind(String label, boolean forPeople, String... codes) {
        this.label = label;
        this.forPeople = forPeople;
        this.codes = List.of(codes);
    }

    public String getLabel() {
        return label;
    }

    /** Si la gasta la población cuando se acaba lo del almacén. */
    public boolean isForPeople() {
        return forPeople;
    }

    public List<String> getCodes() {
        return codes;
    }

    /** La que guarda ese recurso, si hay alguna. */
    public static Optional<ReserveKind> of(String code) {
        return Arrays.stream(values()).filter(k -> k.codes.contains(code)).findFirst();
    }
}
