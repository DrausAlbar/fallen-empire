package com.microgames.fallenempire.battle.dto;

import java.util.Map;

import com.microgames.fallenempire.battle.combat.CombatEngine;
import com.microgames.fallenempire.battle.entities.OrderBehavior;
import com.microgames.fallenempire.battle.entities.OrderType;

/**
 * Icono (Font Awesome) de cada orden en la tarjeta grande del grupo: primero por código (las que comparten
 * comportamiento, como el avance y la patrulla), luego por comportamiento, y si no, uno genérico.
 */
public final class OrderIcons {

    /** Icono de las órdenes sin uno propio. */
    public static final String DEFAULT = "fa-solid fa-circle-dot";

    private static final Map<String, String> BY_CODE = Map.of(
            "ADVANCE", "fa-solid fa-angles-right",
            "PATROL", "fa-solid fa-route",
            CombatEngine.RESUPPLY_ORDER_CODE, "fa-solid fa-boxes-stacked");

    private static final Map<OrderBehavior, String> BY_BEHAVIOR = Map.of(
            OrderBehavior.HOLD, "fa-solid fa-anchor",
            OrderBehavior.FALL_BACK, "fa-solid fa-angles-left",
            OrderBehavior.WITHDRAW, "fa-solid fa-person-walking-arrow-loop-left",
            OrderBehavior.REINFORCE, "fa-solid fa-people-group",
            OrderBehavior.STRIKE, "fa-solid fa-crosshairs",
            OrderBehavior.EFFECT, "fa-solid fa-bolt",
            OrderBehavior.BARRAGE, "fa-solid fa-explosion",
            OrderBehavior.ENERGY_TRANSFER, "fa-solid fa-shield-heart",
            OrderBehavior.RECONNAISSANCE, "fa-solid fa-binoculars");

    private OrderIcons() {
    }

    public static String of(OrderType type) {
        String byCode = BY_CODE.get(type.getCode());
        if (byCode != null) {
            return byCode;
        }
        return BY_BEHAVIOR.getOrDefault(type.getBehavior(), DEFAULT);
    }
}
