package com.microgames.fallenempire.factions.rules;

import java.util.ArrayList;
import java.util.List;

/**
 * Comercio con una facción en su estación (docs/plan-colonias.md 8.2): por ahora a precio fijo, el de referencia
 * más un {@link #DEFAULT_SPREAD_PERCENT} % cuando la facción vende y menos ese % cuando compra. La mercancía va en la
 * bodega de una flota parada en el sistema de la estación (un solo recurso a la vez); los créditos son del imperio.
 * Puras.
 */
public final class MarketRules {

    public static final double DEFAULT_SPREAD_PERCENT = 13;
    public static final double MAX_SPREAD_PERCENT = 90;

    public static final String NO_MARKET = "En este sistema no hay estación de mercado.";
    public static final String NOT_TRADED = "Esta estación no comercia ese recurso.";
    public static final String MOVING = "La flota tiene que estar parada en el sistema de la estación.";
    public static final String ENGAGED = "La flota está combatiendo.";
    public static final String BUSY = "La flota tiene una orden de logística.";
    public static final String NO_HOLD = "La flota no tiene bodega.";
    public static final String MIXED = "La bodega ya lleva otro recurso: véndelo o descárgalo antes.";
    public static final String NO_SPACE = "No cabe tanto en la bodega.";
    public static final String NO_CREDITS = "No tienes créditos suficientes.";
    public static final String NO_CARGO = "La flota no lleva tanto de ese recurso.";
    public static final String BAD_AMOUNT = "La cantidad tiene que ser mayor que 0.";

    private MarketRules() {
    }

    /** Lo que paga el jugador por unidad (la facción vende). */
    public static double sellPrice(double reference, double spreadPercent) {
        return reference * (1 + spreadPercent / 100);
    }

    /** Lo que cobra el jugador por unidad (la facción compra). */
    public static double buyPrice(double reference, double spreadPercent) {
        return reference * (1 - spreadPercent / 100);
    }

    /** Créditos que cuesta comprar esa cantidad (redondeado hacia arriba). */
    public static long cost(double amount, double unitPrice) {
        return (long) Math.ceil(amount * unitPrice - 1e-9);
    }

    /** Créditos que da vender esa cantidad (redondeado hacia abajo). */
    public static long revenue(double amount, double unitPrice) {
        return (long) Math.floor(amount * unitPrice + 1e-9);
    }

    /** Estado de la flota para comerciar. */
    public record Fleet(boolean moving, boolean engaged, boolean busy, double capacity, String cargoResource,
                        double cargoAmount) {
    }

    /** Errores al comprar: la flota, el recurso, el sitio en la bodega y los créditos. */
    public static List<String> buy(Fleet f, boolean traded, String resource, double amount, long cost, long credits) {
        List<String> out = common(f, traded, amount);
        if (!out.isEmpty()) {
            return out;
        }
        if (f.capacity() <= 0) {
            return List.of(NO_HOLD);
        }
        if (f.cargoResource() != null && f.cargoAmount() > 0 && !f.cargoResource().equals(resource)) {
            return List.of(MIXED);
        }
        double held = resource.equals(f.cargoResource()) ? f.cargoAmount() : 0;
        if (held + amount > f.capacity() + 1e-9) {
            out.add(NO_SPACE);
        }
        if (cost > credits) {
            out.add(NO_CREDITS);
        }
        return out;
    }

    /** Errores al vender lo que lleva la bodega. */
    public static List<String> sell(Fleet f, boolean traded, double amount) {
        List<String> out = common(f, traded, amount);
        if (out.isEmpty() && (f.cargoResource() == null || f.cargoAmount() + 1e-9 < amount)) {
            out.add(NO_CARGO);
        }
        return out;
    }

    private static List<String> common(Fleet f, boolean traded, double amount) {
        List<String> out = new ArrayList<>();
        if (f.moving()) {
            out.add(MOVING);
        }
        if (f.engaged()) {
            out.add(ENGAGED);
        }
        if (f.busy()) {
            out.add(BUSY);
        }
        if (!(amount > 0)) {
            out.add(BAD_AMOUNT);
        }
        if (!traded) {
            out.add(NOT_TRADED);
        }
        return out;
    }
}