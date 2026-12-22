package com.microgames.fallenempire.warfare.rules;

/**
 * Lo que un asedio hace a la colonia sitiada. La protección decide por estos efectos, así un objetivo nuevo queda
 * cubierto sin tocar las protecciones.
 *
 * @param cutsTrade   corta la entrada y salida de mercancías y la logística de la colonia
 * @param stealsGoods se lleva mercancías de su almacén
 * @param takesColony cambia el dueño de la colonia
 */
public record SiegeEffects(boolean cutsTrade, boolean stealsGoods, boolean takesColony) {
}