package com.microgames.fallenempire.battle.rules;

import com.microgames.fallenempire.battle.entities.SideRole;

/**
 * Nombres de las zonas tal como los ve cada jugador (la vista de la batalla y el informe). Puro.
 */
public final class ZoneNames {

    /** Tierra de nadie: la zona central del eje. */
    private static final int MIDDLE_ZONE = (BattleRules.FIRST_ZONE + BattleRules.LAST_ZONE) / 2;

    private ZoneNames() {
    }

    /** "Reserva (atacante)" -> "Reserva": en el gráfico las zonas se nombran por su posición, no por bando. */
    public static String shortName(String zoneName) {
        return zoneName.replaceAll("\\s*\\(.*\\)", "").trim();
    }

    /**
     * Nombre de una zona para quien la mira: las suyas sin más ("Frente") y las del enemigo marcadas ("Frente enemigo",
     * "Línea enemiga"), para distinguirlas. Tierra de nadie no es de nadie.
     */
    public static String forViewer(String zoneName, int axisIndex, SideRole viewer) {
        String base = shortName(zoneName);
        boolean enemyZone = viewer == SideRole.ATTACKER
                ? axisIndex > MIDDLE_ZONE
                : axisIndex < MIDDLE_ZONE;
        if (!enemyZone) {
            return base;
        }
        return base + (base.endsWith("a") ? " enemiga" : " enemigo");
    }
}
