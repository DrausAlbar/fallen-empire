package com.microgames.fallenempire.colony;

import com.microgames.fallenempire.colony.catalog.StorageSpace;
import com.microgames.fallenempire.colony.rules.StorageLedger;

/**
 * Lo que se le dice al jugador al terminar un edificio que da almacén: cuánto espacio le queda por repartir, porque nada se
 * reparte solo, o que la reserva se llena sola. Puro.
 */
final class StorageNotice {

    private static final String WHERE = " Repártelo en Almacén.";

    private StorageNotice() {
    }

    /** Una frase para seguir a la de la obra terminada, con su espacio delante. */
    static String built(StorageSpace space, StorageLedger ledger) {
        if (space.isInfrastructure()) {
            return " Su reserva se llena sola.";
        }
        if (space == StorageSpace.ALL_TYPES) {
            return " Hay más espacio de cada tipo sin repartir." + WHERE;
        }
        long free = space == StorageSpace.GENERAL ? ledger.unassignedGeneral() : ledger.unassigned(space.getType());
        String kind = space == StorageSpace.GENERAL ? "general" : "de " + space.getLabel();
        return " Hay " + free + " de espacio " + kind + " sin repartir." + WHERE;
    }
}
