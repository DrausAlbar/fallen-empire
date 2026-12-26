package com.microgames.fallenempire.colony;

import java.util.Set;

/** Quien trae mercancías a las colonias (la logística) dice aquí qué recursos están en camino o pedidos. */
public interface IncomingGoods {

    /** Los códigos de lo que se espera en el almacén de esa colonia (la del planeta, no una luna). */
    Set<String> incoming(Colony root);
}
