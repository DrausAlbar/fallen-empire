package com.microgames.fallenempire.battle.dto;

import java.util.List;

import com.microgames.fallenempire.battle.entities.OrderCategory;

/**
 * Órdenes de la tarjeta grande (columna derecha): lo que hace ahora, la táctica (TacticView) y las órdenes que
 * puede dar, por sección (OrderCategory: Movimientos y Misiones). open: se le pueden dar órdenes ahora; si no,
 * closedReason dice por qué (espectador, batalla terminada, en misión...).
 */
public record OrderPanel(String current, String currentDetail, boolean open, String closedReason,
                         TacticView tactic, List<PanelOrder> orders,
                         GroupOps groups) {             // dividir y reforzar (sección Grupos); null si no se muestra

    /** Secciones de órdenes, en este orden (OrderCategory); Grupos va aparte, con dividir y reforzar (GroupOps). */
    public static final List<String> SECTIONS = java.util.Arrays.stream(OrderCategory.values())
            .filter(c -> c != OrderCategory.GROUPS)
            .map(OrderCategory::getLabel).toList();

    /** Secciones del menú (para la plantilla, que no accede a constantes). */
    public List<String> sections() {
        return SECTIONS;
    }

    /** Las órdenes de una sección, en el orden del menú. */
    public List<PanelOrder> inSection(String section) {
        return orders.stream().filter(o -> section.equals(o.option().group())).toList();
    }

    /** La orden marcada (la dada para la próxima UT, o Mantener posición por defecto); null si ninguna. */
    public PanelOrder selected() {
        return orders.stream().filter(o -> o.option().selected()).findFirst().orElse(null);
    }
}
