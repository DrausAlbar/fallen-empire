package com.microgames.fallenempire.colony.rules;

/** Por qué un recurso da un aviso en una colonia. */
public enum StopReason {
    /** Falta un ingrediente: una receta tiene el lote hecho y no puede sacarlo. */
    INGREDIENT,
    /** Lo que da un edificio no cabe en el almacén. */
    SPACE,
    /** La población no tiene bastante de una necesidad básica. */
    NEED
}
