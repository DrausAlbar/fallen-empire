package com.microgames.fallenempire.battle.dto;

import java.util.List;

/**
 * Una orden de la tarjeta grande: su icono (Font Awesome), sus datos (los mismos que el menú de la batalla) y, si
 * la orden deja elegir el destino, las zonas que se pueden elegir antes de darla (vacío si no; la marcada por
 * defecto es la preferred, o la primera).
 */
public record PanelOrder(String icon, OrderOption option, List<TargetOption> zones) {
    public PanelOrder {
        zones = zones == null ? List.of() : List.copyOf(zones);
    }

    public PanelOrder(String icon, OrderOption option) {
        this(icon, option, List.of());
    }

    /** Es un reconocimiento (la única orden con escala de misión): elige los sensores en destino. */
    public boolean reconnaissance() {
        return option.missionScale() != null && !option.missionScale().isEmpty();
    }

    /** Es un bombardeo: la lista son grupos enemigos objetivo, no zonas. */
    public boolean strike() {
        return "STRIKE".equals(option.targetKind());
    }

    /** Zona marcada al abrir la ficha: la preferida, o la primera. */
    public Long defaultZone() {
        return zones.stream().filter(TargetOption::preferred).map(TargetOption::id).findFirst()
                .orElse(zones.isEmpty() ? null : zones.get(0).id());
    }
}
