package com.microgames.fallenempire.battle.dto;

import java.util.List;

/**
 * Sección Grupos de la tarjeta grande: dividir (separa un número de naves en un grupo nuevo, de 1 a todas menos
 * una: SplitRules) y reforzar (la orden reinforceOrderId: se une a otro grupo propio de su clase, en su zona, en
 * posición y sin órdenes: targets). Cada una con si se puede ahora y, si no, por qué.
 */
public record GroupOps(int ships, boolean splitAvailable, String splitReason, Long reinforceOrderId,
                       boolean reinforceAvailable, String reinforceReason, List<ReinforceTarget> targets) {

    /** Lo menos que se puede separar al dividir. */
    public static final int MIN_SPLIT = com.microgames.fallenempire.battle.orders.SplitRules.MIN_SHIPS;

    /** Lo menos que se puede separar (para la plantilla). */
    public int splitMin() {
        return MIN_SPLIT;
    }

    /** Lo más que se puede separar: todas menos una (el grupo original no queda vacío). */
    public int splitMax() {
        return Math.max(MIN_SPLIT, ships - 1);
    }

    /** Valor inicial del selector: la mitad, redondeada hacia abajo, dentro de los límites. */
    public int splitDefault() {
        return Math.max(MIN_SPLIT, Math.min(splitMax(), ships / 2));
    }
}
