package com.microgames.fallenempire.colony;

import com.microgames.fallenempire.colony.catalog.ConstructionKind;
import com.microgames.fallenempire.game.entities.Game;

/**
 * Lo que hace una obra especial además de quedar como edificio (paso 9.1): la colonia lunar funda la subcolonia de la
 * luna y la base estelar crea la base del sistema. Una pieza por tipo de construcción; {@link ConstructionOrders} le
 * pregunta al encargar y la llama al terminar.
 */
public interface ConstructionEffect {

    ConstructionKind kind();

    /** Por qué no se puede encargar en esa colonia, o null si se puede. */
    String problem(Colony colony);

    /** Al terminar la obra. Si ya no se puede (otra se adelantó), avisa y no hace nada. */
    void complete(Game game, Colony colony, long at);
}