package com.microgames.fallenempire.battle.entities;

/**
 * Tipo de una orden (OrderType) y sección del menú en la que sale, en este orden. Las tácticas no son OrderType: van
 * aparte (Tactic). Una orden sin categoría es de las antiguas, en rediseño: no se ofrece ni se admite.
 */
public enum OrderCategory {
    /** Cambian la posición del grupo: Mantener posición, Avanzar, Repliegue y Retirada. */
    MOVEMENT("Movimientos"),
    /** Ligadas a las naves. */
    MISSION("Misiones"),
    /** Cambian los grupos: Reforzar (unirse a otro de su clase y zona). Dividir no es una orden: BattleOrderService.splitGroup. */
    GROUPS("Grupos");

    private final String label;

    OrderCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
